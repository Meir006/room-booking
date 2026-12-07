package kz.sdu.roombooking.booking.state;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.RejectionReason;

public interface BookingState {

    void addContribution(BookingRequest request);

    void approve(BookingRequest request);

    void reject(BookingRequest request);

    void administrativeReject(BookingRequest request, RejectionReason reason);
}
