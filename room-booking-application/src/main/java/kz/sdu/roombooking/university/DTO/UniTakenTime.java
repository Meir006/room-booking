package kz.sdu.roombooking.university.DTO;

import java.time.LocalDate;
import java.time.LocalTime;

public record UniTakenTime(String room, LocalDate day, LocalTime startTime, LocalTime endTime) {}