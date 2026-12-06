package kz.sdu.roombooking.university.dto;

public record UniLoginResponse(boolean authenticated, String studentId, String fullName, String major) {}