package kz.sdu.roombooking.booking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;

import kz.sdu.roombooking.exception.ConflictException;
import org.junit.jupiter.api.Test;

class BookingRequestAdministrativeRejectTest {

    private BookingRequest newRequest() {
        RoomSlot slot = new RoomSlot("A101", LocalDate.of(2026, 12, 10),
                LocalTime.of(9, 30), LocalTime.of(10, 30));
        return new BookingRequest(slot, 240107038L);
    }

    @Test
    void pendingRequestIsRejectedWithTheGivenReason() {
        BookingRequest request = newRequest();

        request.administrativeReject(RejectionReason.ROOM_UNAVAILABLE);

        assertEquals(BookingStatus.REJECTED, request.getStatus());
        assertEquals(RejectionReason.ROOM_UNAVAILABLE, request.getRejectionReason());
        assertTrue(request.isRoomUnavailable());
    }

    @Test
    void approvedRequestIsRejectedToo() {
        BookingRequest request = newRequest();
        request.approve();

        request.administrativeReject(RejectionReason.ROOM_UNAVAILABLE);

        assertEquals(BookingStatus.REJECTED, request.getStatus());
        assertEquals(RejectionReason.ROOM_UNAVAILABLE, request.getRejectionReason());
    }

    @Test
    void alreadyRejectedRequestKeepsItsFirstReason() {
        BookingRequest request = newRequest();
        request.reject();

        request.administrativeReject(RejectionReason.ROOM_UNAVAILABLE);

        assertEquals(RejectionReason.ANOTHER_REQUEST_APPROVED, request.getRejectionReason());
        assertFalse(request.isRoomUnavailable());
    }

    @Test
    void rejectedRequestAcceptsNoMoreContributions() {
        BookingRequest request = newRequest();
        request.administrativeReject(RejectionReason.ROOM_UNAVAILABLE);

        assertThrows(ConflictException.class, request::addContribution);
    }

    @Test
    void normalRejectStillFailsForApprovedRequests() {
        BookingRequest request = newRequest();
        request.approve();

        assertThrows(ConflictException.class, request::reject);
    }
}
