package kz.sdu.roombooking.booking.state;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.model.RejectionReason;

public class PendingState implements BookingState {

    @Override
    public void addContribution(BookingRequest request) {
        request.setContributions(request.getContributions() + 1);
    }

    @Override
    public void approve(BookingRequest request) {
        request.setStatus(BookingStatus.APPROVED);
        request.setState(new ApprovedState());
    }

    @Override
    public void reject(BookingRequest request) {
        request.setStatus(BookingStatus.REJECTED);
        request.setRejectionReason(RejectionReason.ANOTHER_REQUEST_APPROVED);
        request.setState(new RejectedState());
    }

    @Override
    public void administrativeReject(BookingRequest request, RejectionReason reason) {
        request.setStatus(BookingStatus.REJECTED);
        request.setRejectionReason(reason);
        request.setState(new RejectedState());
    }
}
