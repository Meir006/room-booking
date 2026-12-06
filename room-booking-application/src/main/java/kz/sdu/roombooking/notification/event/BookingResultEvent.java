package kz.sdu.roombooking.notification.event;

import java.time.LocalDate;
import java.time.LocalTime;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.model.RejectionReason;
import kz.sdu.roombooking.booking.model.RoomSlot;

// published when a booking request is approved or rejected
public record BookingResultEvent(
        Long userId,
        Long bookingRequestId,
        BookingStatus status,
        RejectionReason rejectionReason,
        String room,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime) {

    public static BookingResultEvent from(BookingRequest request) {
        RoomSlot slot = request.getRoomSlot();
        return new BookingResultEvent(request.getUserId(), request.getId(), request.getStatus(),
                request.getRejectionReason(),
                slot.getRoom(), slot.getDate(), slot.getStartTime(), slot.getEndTime());
    }
}
