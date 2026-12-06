package kz.sdu.roombooking.booking.state;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.RejectionReason;

public interface BookingState {

    void addContribution(BookingRequest request);

    void approve(BookingRequest request);

    void reject(BookingRequest request);

    // rejection by the system (not by the normal flow): works from any state and never throws
    void administrativeReject(BookingRequest request, RejectionReason reason);
}
