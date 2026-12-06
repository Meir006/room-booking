package kz.sdu.roombooking.contribution.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.RoomSlot;
import kz.sdu.roombooking.booking.service.BookingService;
import kz.sdu.roombooking.contribution.model.ContributionRequest;
import kz.sdu.roombooking.contribution.model.ContributionStatus;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import kz.sdu.roombooking.exception.ContributionNotAllowedException;
import kz.sdu.roombooking.notification.event.ContributionRequestedEvent;
import kz.sdu.roombooking.university.UniversityClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.client.ResourceAccessException;

// ContributionService.sendRequest with every dependency mocked: fast tests of the rules around a request.
class ContributionServiceTest {

    private static final long SENDER = 240107038L;
    private static final long RECEIVER = 240107010L;

    private final ContributionRequestRepository contributions = mock(ContributionRequestRepository.class);
    private final BookingService bookingService = mock(BookingService.class);
    private final UniversityClient universityClient = mock(UniversityClient.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final ContributionService service = new ContributionService(contributions, bookingService, universityClient, eventPublisher);

    private BookingRequest openBooking;

    @BeforeEach
    void setUp() {
        RoomSlot slot = new RoomSlot("A101", LocalDate.of(2026, 12, 10), LocalTime.of(9, 30), LocalTime.of(10, 30));
        openBooking = new BookingRequest(slot, SENDER);
        openBooking.setId(1L);

        when(bookingService.bookingStatus(1L, SENDER)).thenReturn(openBooking);
        when(universityClient.studentExists(anyString())).thenReturn(true);
        when(contributions.save(any(ContributionRequest.class))).thenAnswer(call -> call.getArgument(0));
    }

    // 1) success case
    @Test
    void requestIsSavedAndTheEmailEventIsPublished() {
        ContributionRequest saved = service.sendRequest(1L, SENDER, RECEIVER, "  Please help  ");

        assertEquals("Please help", saved.getMessage());
        assertEquals(ContributionStatus.PENDING, saved.getStatus());
        verify(eventPublisher).publishEvent(any(ContributionRequestedEvent.class));

        System.out.println("\n\n SUCCESS: Contribution request is saved and the event for mail is published \n\n");
    }

    // 2) business-rule failures
    @Test
    void studentCannotAskThemselves() {
        assertThrows(ContributionNotAllowedException.class, () -> service.sendRequest(1L, SENDER, SENDER, "Please help"));

        verify(contributions, never()).save(any());

        System.out.println("\n\n SUCCESS: Student could not ask themselves for contributions \n\n");
    }

    @Test
    void closedBookingRequestCannotReceiveContributionRequests() {
        openBooking.reject();

        assertThrows(ContributionNotAllowedException.class, () -> service.sendRequest(1L, SENDER, RECEIVER, "Please help"));

        verify(contributions, never()).save(any());

        System.out.println("\n\n SUCCESS: Rejected booking request could not send contribution request \n\n");
    }

    // 5) a duplicate request does not repeat the operation
    @Test
    void sameStudentCannotBeAskedTwice() {
        when(contributions.existsByBookingRequestIdAndReceiverId(1L, RECEIVER)).thenReturn(true);

        assertThrows(ContributionNotAllowedException.class, () -> service.sendRequest(1L, SENDER, RECEIVER, "Please help"));

        verify(contributions, never()).save(any());
        verifyNoInteractions(eventPublisher);

        System.out.println("\n\n SUCCESS: Could not ask same student for contribution twice \n\n");
    }

    // the university service is down, the request fails cleanly and nothing is saved or announced
    @Test
    void unavailableUniversityServiceBlocksTheRequestAndSavesNothing() {
        when(universityClient.studentExists("240107010")).thenThrow(new ResourceAccessException("connection refused"));

        ContributionNotAllowedException error = assertThrows(ContributionNotAllowedException.class,
                () -> service.sendRequest(1L, SENDER, RECEIVER, "Please help"));

        assertTrue(error.getMessage().contains("unavailable"));
        verify(contributions, never()).save(any());
        verifyNoInteractions(eventPublisher);

        System.out.println("\n\n SUCCESS: Cleanly handled the university service failure \n\n");
    }
    
}
