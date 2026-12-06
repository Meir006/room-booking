package kz.sdu.roombooking.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.model.RejectionReason;
import kz.sdu.roombooking.notification.event.BookingResultEvent;
import kz.sdu.roombooking.notification.event.ContributionRequestedEvent;

// Turns events into emails. It runs only after the transaction has been committed (so nobody is
// told about something that was rolled back) and in the background (so a slow mail server
// does not slow down the request).
@Component
public class NotificationListener {

    private final EmailSender emailSender;
    private final String baseUrl;

    public NotificationListener(EmailSender emailSender, @Value("${app.base-url}") String baseUrl) {
        this.emailSender = emailSender;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onContributionRequested(ContributionRequestedEvent event) {
        String subject = "Contribution request for room " + event.room() + " on " + event.date();
        String body = """
                Student %d asked you to contribute to their room booking.

                Room: %s
                Date: %s
                Time: %s - %s

                Message from the student:
                %s

                Open the request to accept or decline it:
                %s/contribution/%d
                """.formatted(event.senderId(), event.room(), event.date(),
                event.startTime(), event.endTime(), event.message(),
                baseUrl, event.contributionId());

        emailSender.send(event.receiverId(), subject, body);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onBookingResult(BookingResultEvent event) {
        if (event.status() == BookingStatus.APPROVED) {
            sendApproved(event);
        } else if (event.status() == BookingStatus.REJECTED) {
            sendRejected(event);
        }
    }

    private void sendApproved(BookingResultEvent event) {
        String subject = "Your booking of room " + event.room() + " was approved";
        String body = """
                Your booking request was approved.

                Room: %s
                Date: %s
                Time: %s - %s

                Details:
                %s/booking/%d
                """.formatted(event.room(), event.date(), event.startTime(), event.endTime(),
                baseUrl, event.bookingRequestId());

        emailSender.send(event.userId(), subject, body);
    }

    private void sendRejected(BookingResultEvent event) {
        String reason = event.rejectionReason() == RejectionReason.ROOM_UNAVAILABLE
                ? "This room is no longer available at the chosen time."
                : "Another request for this room and time was approved first.";

        String subject = "Your booking of room " + event.room() + " was rejected";
        String body = """
                Your booking request was rejected.
                %s

                Room: %s
                Date: %s
                Time: %s - %s

                You can request a different room here:
                %s/booking
                """.formatted(reason, event.room(), event.date(), event.startTime(), event.endTime(),
                baseUrl);

        emailSender.send(event.userId(), subject, body);
    }
}
