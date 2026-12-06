package kz.sdu.roombooking.booking.state;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.model.RejectionReason;
import kz.sdu.roombooking.exception.ConflictException;

public class ApprovedState implements BookingState {

    @Override
    public void addContribution(BookingRequest request) {
        throw new ConflictException("Approved booking requests cannot accept contributions");
    }

    @Override
    public void approve(BookingRequest request) {
        throw new ConflictException("Booking request is already approved");
    }

    @Override
    public void reject(BookingRequest request) {
        throw new ConflictException("Booking request is already approved");
    }

    @Override
    public void administrativeReject(BookingRequest request, RejectionReason reason) {
        request.setStatus(BookingStatus.REJECTED);
        request.setRejectionReason(reason);
        request.setState(new RejectedState());
    }
}