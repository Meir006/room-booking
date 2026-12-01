package kz.sdu.roombooking.exception;

public class ContributionNotAllowedException extends RuntimeException {

    private final Long bookingRequestId;

    public ContributionNotAllowedException(Long bookingRequestId, String message) {
        super(message);
        this.bookingRequestId = bookingRequestId;
    }

    public Long getBookingRequestId() {
        return bookingRequestId;
    }
}