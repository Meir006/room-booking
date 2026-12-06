package kz.sdu.roombooking.booking.model;

public enum RejectionReason {
    ANOTHER_REQUEST_APPROVED,   // another request for the same slot got its contributions first
    ROOM_UNAVAILABLE            // the university timetable changed and the slot is no longer free
}
