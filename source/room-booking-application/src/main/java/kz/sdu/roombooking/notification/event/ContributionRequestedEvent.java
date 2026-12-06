package kz.sdu.roombooking.notification.event;

import java.time.LocalDate;
import java.time.LocalTime;

import kz.sdu.roombooking.booking.model.RoomSlot;
import kz.sdu.roombooking.contribution.model.ContributionRequest;

// published when a student asks another student to contribute; holds plain values only,
// because the email is sent after the transaction, when lazy entities cannot be loaded any more
public record ContributionRequestedEvent(
        Long contributionId,
        Long senderId,
        Long receiverId,
        String message,
        String room,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime) {

    public static ContributionRequestedEvent from(ContributionRequest contribution) {
        RoomSlot slot = contribution.getBookingRequest().getRoomSlot();
        return new ContributionRequestedEvent(contribution.getId(), contribution.getSenderId(),
                contribution.getReceiverId(), contribution.getMessage(),
                slot.getRoom(), slot.getDate(), slot.getStartTime(), slot.getEndTime());
    }
}
