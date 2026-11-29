package kz.sdu.roombooking.contribution.model;

import jakarta.persistence.*;
import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.exception.ContributionClosedException;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "contribution_requests",
        uniqueConstraints = {@UniqueConstraint(name = "uq_contribution_booking_receiver",
        columnNames = {"booking_request_id", "receiverId"})})
@Getter
@Setter
@NoArgsConstructor
public class ContributionRequest {

    public static final int MESSAGE_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_request_id", nullable = false)
    private BookingRequest bookingRequest;

    @Column(nullable = false)
    private Long senderId;

    @Column(nullable = false)
    private Long receiverId;

    @Column(length = MESSAGE_MAX_LENGTH)
    private String message;

    @Enumerated(EnumType.STRING)
    private ContributionStatus status = ContributionStatus.PENDING;

    public ContributionRequest(BookingRequest bookingRequest, Long senderId, Long receiverId, String message) {
        this.bookingRequest = bookingRequest;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.message = message;
    }

    public void accept() {
        requirePending();
        status = ContributionStatus.ACCEPTED;
    }

    public void decline() {
        requirePending();
        status = ContributionStatus.DECLINED;
    }

    public boolean isReceivedBy(Long userId) {
        return receiverId.equals(userId);
    }

    // used by the status page to decide whether to show the buttons
    public boolean isActionable() {
        return status == ContributionStatus.PENDING
                && bookingRequest.getStatus() == BookingStatus.PENDING;
    }

    public void requirePending() {
        if (status != ContributionStatus.PENDING) {
            throw new ContributionClosedException(id,
                    "This contribution request was already " + status.name().toLowerCase() + ".");
        }
    }

    // accepted, and the booking is still waiting for its other contributions
    public boolean isActive() {
        return status == ContributionStatus.ACCEPTED
                && bookingRequest.getStatus() == BookingStatus.PENDING;
    }
}
