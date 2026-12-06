package kz.sdu.roombooking.university.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;

import kz.sdu.roombooking.booking.repository.BookingRequestRepository;
import kz.sdu.roombooking.booking.repository.RoomSlotRepository;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import kz.sdu.roombooking.contribution.service.ContributionAutoDeclineService;
import kz.sdu.roombooking.university.UniversityClient;
import kz.sdu.roombooking.university.dto.UniTakenTime;

@ExtendWith(MockitoExtension.class)
class RoomSlotGenerationServiceTest {

    @Mock UniversityClient universityClient;
    @Mock RoomSlotRepository roomSlotRepository;
    @Mock BookingRequestRepository bookingRequestRepository;
    @Mock ContributionRequestRepository contributionRequestRepository;
    @Mock ContributionAutoDeclineService contributionAutoDeclineService;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock TransactionTemplate transactionTemplate;

    RoomSlotGenerationService service;

    @BeforeEach
    void setUp() {
        // Clock is needed: refresh() calls LocalDateTime.now(clock) before anything else
        Clock clock = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneId.of("UTC"));
        service = new RoomSlotGenerationService(
                universityClient,
                roomSlotRepository,
                bookingRequestRepository,
                contributionRequestRepository,
                contributionAutoDeclineService,
                eventPublisher,
                transactionTemplate,
                clock);
    }

    @AfterEach
    void tearDown() {
        service.stopExecutor();   // stops the debounce thread
    }

    @Test
    void refresh_universityDown_doesNotTouchDatabase() {
        when(universityClient.getRooms()).thenThrow(new ResourceAccessException("down"));

        service.refresh();

        verifyNoInteractions(roomSlotRepository, bookingRequestRepository,
                contributionRequestRepository, transactionTemplate);
    }

    @Test
    void overlaps_detectsOverlapAndTouchingBounds() {
        var lesson = new UniTakenTime("B201", null, LocalTime.of(10, 0), LocalTime.of(11, 0));

        // slot 10:30-11:30 overlaps lesson 10:00-11:00
        assertTrue(RoomSlotGenerationService.overlaps(LocalTime.of(10, 30), LocalTime.of(11, 30), lesson));
        // slot 11:00-12:00 only touches it
        assertFalse(RoomSlotGenerationService.overlaps(LocalTime.of(11, 0), LocalTime.of(12, 0), lesson));
        // slot 9:00-10:00 only touches it from the other side
        assertFalse(RoomSlotGenerationService.overlaps(LocalTime.of(9, 0), LocalTime.of(10, 0), lesson));
    }
}
