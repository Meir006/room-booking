package kz.sdu.roombooking.university.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import kz.sdu.roombooking.booking.model.RoomSlot;
import kz.sdu.roombooking.booking.repository.BookingRequestRepository;
import kz.sdu.roombooking.booking.repository.RoomSlotRepository;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import kz.sdu.roombooking.university.UniversityClient;
import kz.sdu.roombooking.university.dto.UniRoom;
import kz.sdu.roombooking.university.dto.UniTakenTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

@Slf4j
@Service
@RequiredArgsConstructor
public class RoomSlotGenerationService {

    private static final LocalTime FIRST_START = LocalTime.of(9, 30);
    private static final int SLOTS_PER_DAY = 8;   // starts -> 9:30 ; ends -> 16:30
    private static final int FROM_OFFSET_DAYS = 2;
    private static final int TO_OFFSET_DAYS = 9;

    private final UniversityClient universityClient;
    private final RoomSlotRepository roomSlotRepository;
    private final BookingRequestRepository bookingRequestRepository;
    private final ContributionRequestRepository contributionRequestRepository;

    private record SlotKey(String room, LocalDate day, LocalTime start) {}

    @EventListener(ApplicationReadyEvent.class)   // at the start of the application
    @Scheduled(cron = "0 0 3 * * *")              // every day at 3:00 we refresh
    @Transactional
    public void refresh() {
        LocalDate today = LocalDate.now();
        LocalDate from = today.plusDays(FROM_OFFSET_DAYS);
        LocalDate to = today.plusDays(TO_OFFSET_DAYS);

        List<UniRoom> rooms;
        List<UniTakenTime> taken;
        try {
            rooms = universityClient.getRooms();          // step 1
            taken = universityClient.getTaken(from, to);  // step 2
        } catch (RestClientException e) {
            log.warn("University service unavailable, slots not refreshed: {}", e.getMessage());
            return;
        }

        deleteOldSlots(today);
        roomSlotRepository.saveAll(buildSlots(rooms, taken, from, to));  // steps 3-5
    }

    // sequence: dependent ones then dependencies
    private void deleteOldSlots(LocalDate before) {
        contributionRequestRepository.deleteByRoomSlotDateBefore(before);
        bookingRequestRepository.deleteByRoomSlotDateBefore(before);
        roomSlotRepository.deleteByDateBefore(before);
    }

    private List<RoomSlot> buildSlots(List<UniRoom> rooms, List<UniTakenTime> taken,
                                      LocalDate from, LocalDate to) {
        // slots that are already in the db -> we do not create them again
        Set<SlotKey> existing = roomSlotRepository.findByDateBetween(from, to).stream()
                .map(s -> new SlotKey(s.getRoom(), s.getDate(), s.getStartTime()))
                .collect(Collectors.toSet());

        List<RoomSlot> result = new ArrayList<>();
        for (UniRoom room : rooms) {
            for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
                if (isWeekend(day)) {
                    continue;
                }
                for (int i = 0; i < SLOTS_PER_DAY; i++) {
                    LocalTime start = FIRST_START.plusHours(i);
                    LocalTime end = start.plusHours(1);

                    if (!isTaken(taken, room.code(), day, start, end)
                            && !existing.contains(new SlotKey(room.code(), day, start))) {  //checking for existence in booking abb db
                        result.add(new RoomSlot(room.code(), day, start, end));
                    }
                }
            }
        }
        return result;
    }

    private static boolean isTaken(List<UniTakenTime> taken, String room, LocalDate day,
                                   LocalTime start, LocalTime end) {
        return taken.stream().anyMatch(t ->
                t.room().equals(room) && t.day().equals(day) && overlaps(start, end, t));
    }

    static boolean overlaps(LocalTime slotStart, LocalTime slotEnd, UniTakenTime taken) {
        return slotStart.isBefore(taken.endTime()) && slotEnd.isAfter(taken.startTime());
    }

    private static boolean isWeekend(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}