package kz.sdu.roombooking.university.DTO;

public record UniLoginResponse(boolean authenticated, String studentId, String fullName, String major) {}