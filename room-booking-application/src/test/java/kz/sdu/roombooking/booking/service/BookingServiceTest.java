package kz.sdu.roombooking.booking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.model.RejectionReason;
import kz.sdu.roombooking.booking.model.RoomSlot;
import kz.sdu.roombooking.booking.repository.BookingRequestRepository;
import kz.sdu.roombooking.booking.repository.RoomSlotRepository;
import kz.sdu.roombooking.contribution.model.ContributionRequest;
import kz.sdu.roombooking.contribution.model.ContributionStatus;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import kz.sdu.roombooking.contribution.service.ContributionAutoDeclineService;
import kz.sdu.roombooking.contribution.service.ContributionService;
import kz.sdu.roombooking.exception.ActiveRequestExistsException;
import kz.sdu.roombooking.exception.ConflictException;
import kz.sdu.roombooking.exception.ContributionClosedException;
import kz.sdu.roombooking.exception.ResourceNotFoundException;
import kz.sdu.roombooking.exception.UnauthenticatedException;
import kz.sdu.roombooking.support.FixedClockTestConfig;
import kz.sdu.roombooking.university.UniversityClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// The real BookingService, ContributionService and repositories on an in-memory database.
// Only the university service is replaced by a mock. Every test runs in a transaction that is rolled back.
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@Import({BookingService.class, ContributionService.class, ContributionAutoDeclineService.class,
        FixedClockTestConfig.class})
class BookingServiceTest {

    private static final Long OWNER = 240107038L;
    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);   // after the fixed "today"

    @Autowired
    private BookingService bookingService;
    @Autowired
    private ContributionService contributionService;
    @Autowired
    private RoomSlotRepository roomSlots;
    @Autowired
    private BookingRequestRepository bookingRequests;
    @Autowired
    private ContributionRequestRepository contributionRequests;

    @MockitoBean
    private UniversityClient universityClient;

    @BeforeEach
    void everyStudentExists() {
        when(universityClient.studentExists(anyString())).thenReturn(true);
    }

    private RoomSlot freeSlot(String room) {
        return roomSlots.save(new RoomSlot(room, DAY, LocalTime.of(9, 30), LocalTime.of(10, 30)));
    }

    // the owner asks the receiver to contribute and the receiver accepts
    private void askAndAccept(Long bookingRequestId, Long receiver) {
        ContributionRequest asked = contributionService.sendRequest(bookingRequestId, OWNER, receiver, "Please help");
        contributionService.accept(asked.getId(), receiver);
    }

    // 1) booking request is created
    @Test
    void studentCanCreateRequest() {
        RoomSlot slot = freeSlot("A101");

        BookingRequest request = bookingService.createBooking(slot.getId(), OWNER);

        assertNotNull(request.getId());
        assertEquals(BookingStatus.PENDING, request.getStatus());
        assertEquals(0, request.getContributions());
        assertEquals(OWNER, request.getUserId());
        assertTrue(roomSlots.findById(slot.getId()).orElseThrow().isFree());   // taken only once approved

        System.out.println("\n\n SUCCESS: Booking request created \n\n");
    }

    // the whole approval flow
    @Test
    void approvalFlow() {
        RoomSlot slot = freeSlot("A101");
        BookingRequest winner = bookingService.createBooking(slot.getId(), OWNER);
        BookingRequest competitor = bookingService.createBooking(slot.getId(), 240107010L);
        ContributionRequest competitorsAsk = contributionService.sendRequest(
                competitor.getId(), 240107010L, 240107020L, "Please help");

        for (long receiver = 240107001L; receiver <= 240107005L; receiver++) {
            askAndAccept(winner.getId(), receiver);
        }

        BookingRequest approved = bookingRequests.findWithRoomSlotById(winner.getId()).orElseThrow();
        assertEquals(BookingStatus.APPROVED, approved.getStatus());
        assertFalse(approved.getRoomSlot().isFree());
        System.out.println("\n\n SUCCESS: Booking request accepted \n\n");

        BookingRequest rejected = bookingRequests.findById(competitor.getId()).orElseThrow();
        assertEquals(BookingStatus.REJECTED, rejected.getStatus());
        assertEquals(RejectionReason.ANOTHER_REQUEST_APPROVED, rejected.getRejectionReason());

        System.out.println("\n\n SUCCESS: Another booking request rejected \n\n");

        // nobody can answer the competitor's contribution request any more, so it was declined
        assertEquals(ContributionStatus.DECLINED,
                contributionRequests.findById(competitorsAsk.getId()).orElseThrow().getStatus());
        // the contributions that made the booking succeed stay accepted
        assertEquals(1, contributionRequests
                .findAllByReceiverIdAndStatus(240107001L, ContributionStatus.ACCEPTED).size());

        System.out.println("\n\n SUCCESS: All leftover contributions were denied, accepted stay accepted \n\n");
    }

    // 2) business rule failures
    @Test
    void studentWithRequestCannotCreateAnother() {
        BookingRequest first = bookingService.createBooking(freeSlot("A101").getId(), OWNER);
        Long otherSlotId = freeSlot("A102").getId();

        ActiveRequestExistsException error = assertThrows(ActiveRequestExistsException.class,
                () -> bookingService.createBooking(otherSlotId, OWNER));

        assertEquals(first.getId(), error.getRequestId());

        System.out.println("\n\n SUCCESS: A student couldnt create a second booking request \n\n");
    }

    @Test
    void bookedSlotCannotBeRequested() {
        RoomSlot slot = freeSlot("A101");
        slot.setFree(false);

        assertThrows(ConflictException.class, () -> bookingService.createBooking(slot.getId(), OWNER));

        System.out.println("\n\n SUCCESS: A student couldnt book a taken slot \n\n");
    }

    // 3) a booking that has already ended no longer blocks the student from booking again
    @Test
    void studentCanBookAfterPreviousBookingEnded() {
        // the fixed "now" is 2026-12-07 10:00, so this slot ended an hour ago
        RoomSlot endedSlot = roomSlots.save(new RoomSlot("A101", LocalDate.of(2026, 12, 7),
                LocalTime.of(8, 0), LocalTime.of(9, 0)));
        bookingRequests.save(new BookingRequest(endedSlot, OWNER));   // still PENDING, but over

        BookingRequest next = bookingService.createBooking(freeSlot("A102").getId(), OWNER);

        assertNotNull(next.getId());
        assertEquals(BookingStatus.PENDING, next.getStatus());

        System.out.println("\n\n SUCCESS: A student can book after last booking ended \n\n");
    }

    // a rejected request does not block the student either
    @Test
    void studentCanBookAfterRejectedRequest() {
        BookingRequest rejected = bookingService.createBooking(freeSlot("A101").getId(), OWNER);
        rejected.reject();

        BookingRequest next = bookingService.createBooking(freeSlot("A102").getId(), OWNER);

        assertEquals(BookingStatus.PENDING, next.getStatus());

        System.out.println("\n\n SUCCESS: A student can book after last booking was rejected \n\n");
    }

    // 5) repeated request does not repeat the operation
    @Test
    void acceptingTheSameContributionTwiceCountsOnlyOnce() {
        BookingRequest request = bookingService.createBooking(freeSlot("A101").getId(), OWNER);
        ContributionRequest asked = contributionService.sendRequest(request.getId(), OWNER, 240107001L, "Please help");
        contributionService.accept(asked.getId(), 240107001L);

        assertThrows(ContributionClosedException.class,
                () -> contributionService.accept(asked.getId(), 240107001L));

        assertEquals(1, bookingRequests.findById(request.getId()).orElseThrow().getContributions());

        System.out.println("\n\n SUCCESS: A repeated request does not end up duplicated \n\n");
    }

    // unauthorized user cannot access another's data 
    @Test
    void studentCannotSeeElsesBookingRequest() {
        BookingRequest request = bookingService.createBooking(freeSlot("A101").getId(), OWNER);

        assertThrows(ResourceNotFoundException.class, () -> bookingService.bookingStatus(request.getId(), 240107010L));
        assertThrows(UnauthenticatedException.class, () -> bookingService.bookingStatus(request.getId(), null));
        assertEquals(request.getId(), bookingService.bookingStatus(request.getId(), OWNER).getId());

        System.out.println("\n\n SUCCESS: An unauthenticated/wrong student cannot access other students bookings \n\n");
    }
}
