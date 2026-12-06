package kz.sdu.roombooking.contribution.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.RoomSlot;
import kz.sdu.roombooking.contribution.model.ContributionRequest;
import kz.sdu.roombooking.contribution.model.ContributionStatus;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContributionAutoDeclineServiceTest {

    private ContributionRequestRepository repository;
    private ContributionAutoDeclineService service;
    private BookingRequest booking;

    @BeforeEach
    void setUp() {
        repository = mock(ContributionRequestRepository.class);
        service = new ContributionAutoDeclineService(repository);

        RoomSlot slot = new RoomSlot("A101", LocalDate.of(2026, 12, 10),
                LocalTime.of(9, 30), LocalTime.of(10, 30));
        booking = new BookingRequest(slot, 240107038L);
        booking.setId(1L);
    }

    private ContributionRequest contribution(long receiverId) {
        return new ContributionRequest(booking, 240107038L, receiverId, "please help");
    }

    @Test
    void pendingContributionsAreDeclined() {
        ContributionRequest first = contribution(1L);
        ContributionRequest second = contribution(2L);
        when(repository.findAllByBookingRequestIdInAndStatus(any(), any()))
                .thenReturn(List.of(first, second));

        int declined = service.declinePendingFor(List.of(1L));

        assertEquals(2, declined);
        assertEquals(ContributionStatus.DECLINED, first.getStatus());
        assertEquals(ContributionStatus.DECLINED, second.getStatus());
    }

    @Test
    void anAcceptedContributionIsNeverDeclined() {
        ContributionRequest accepted = contribution(1L);
        accepted.accept();
        ContributionRequest pending = contribution(2L);
        when(repository.findAllByBookingRequestIdInAndStatus(any(), any()))
                .thenReturn(List.of(accepted, pending));

        int declined = service.declinePendingFor(List.of(1L));

        assertEquals(1, declined);
        assertEquals(ContributionStatus.ACCEPTED, accepted.getStatus());
        assertEquals(ContributionStatus.DECLINED, pending.getStatus());
    }

    @Test
    void nothingHappensWithoutBookingRequestIds() {
        assertEquals(0, service.declinePendingFor(List.of()));
        assertEquals(0, service.declinePendingFor(null));

        verifyNoInteractions(repository);
    }

    @Test
    void onlyPendingContributionsAreAskedFromTheRepository() {
        when(repository.findAllByBookingRequestIdInAndStatus(any(), any())).thenReturn(List.of());

        service.declinePendingFor(List.of(1L, 2L));

        verify(repository).findAllByBookingRequestIdInAndStatus(List.of(1L, 2L), ContributionStatus.PENDING);
    }
}
