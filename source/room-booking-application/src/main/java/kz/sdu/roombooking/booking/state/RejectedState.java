package kz.sdu.roombooking.booking.state;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.RejectionReason;
import kz.sdu.roombooking.exception.ConflictException;

public class RejectedState implements BookingState {

    @Override
    public void addContribution(BookingRequest request) {
        throw new ConflictException("Rejected booking requests cannot accept contributions");
    }

    @Override
    public void approve(BookingRequest request) {
        throw new ConflictException("Booking request is already rejected");
    }

    @Override
    public void reject(BookingRequest request) {
        throw new ConflictException("Booking request is already rejected");
    }

    @Override
    public void administrativeReject(BookingRequest request, RejectionReason reason) {
        // already rejected: nothing to do, and the first reason stays
    }
}
