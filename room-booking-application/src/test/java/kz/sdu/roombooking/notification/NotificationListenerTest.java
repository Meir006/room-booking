package kz.sdu.roombooking.notification;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDate;
import java.time.LocalTime;

import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.model.RejectionReason;
import kz.sdu.roombooking.notification.event.BookingResultEvent;
import kz.sdu.roombooking.notification.event.ContributionRequestedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotificationListenerTest {

    private final EmailSender emailSender = mock(EmailSender.class);
    private final NotificationListener listener = new NotificationListener(emailSender, "http://localhost:8080/");

    private BookingResultEvent bookingEvent(BookingStatus status, RejectionReason reason) {
        return new BookingResultEvent(240107010L, 7L, status, reason, "A101",
                LocalDate.of(2026, 12, 10), LocalTime.of(9, 30), LocalTime.of(10, 30));
    }

    @Test
    void contributionRequestEmailGoesToTheReceiver() {
        listener.onContributionRequested(new ContributionRequestedEvent(12L, 240107038L, 240107010L,
                "please help me", "A101", LocalDate.of(2026, 12, 10), LocalTime.of(9, 30), LocalTime.of(10, 30)));

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(240107010L), subject.capture(), body.capture());

        assertTrue(subject.getValue().contains("A101"));
        assertTrue(body.getValue().contains("240107038"));
        assertTrue(body.getValue().contains("please help me"));
        assertTrue(body.getValue().contains("http://localhost:8080/contribution/12"));
    }

    @Test
    void approvedBookingEmailGoesToTheOwner() {
        listener.onBookingResult(bookingEvent(BookingStatus.APPROVED, null));

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(240107010L), subject.capture(), body.capture());

        assertTrue(subject.getValue().contains("approved"));
        assertTrue(body.getValue().contains("http://localhost:8080/booking/7"));
    }

    @Test
    void rejectedBookingEmailExplainsTheReason() {
        listener.onBookingResult(bookingEvent(BookingStatus.REJECTED, RejectionReason.ROOM_UNAVAILABLE));

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(240107010L), subject.capture(), body.capture());

        assertTrue(subject.getValue().contains("rejected"));
        assertTrue(body.getValue().contains("no longer available"));
    }

    @Test
    void rejectedBecauseAnotherRequestWonSaysSo() {
        listener.onBookingResult(bookingEvent(BookingStatus.REJECTED, RejectionReason.ANOTHER_REQUEST_APPROVED));

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(240107010L), org.mockito.ArgumentMatchers.anyString(), body.capture());

        assertTrue(body.getValue().contains("approved first"));
    }

    @Test
    void pendingBookingSendsNothing() {
        listener.onBookingResult(bookingEvent(BookingStatus.PENDING, null));

        verifyNoInteractions(emailSender);
    }
}
