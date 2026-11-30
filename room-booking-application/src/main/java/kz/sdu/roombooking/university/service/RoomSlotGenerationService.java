package kz.sdu.roombooking.university.service;

import java.time.Clock;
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
import kz.sdu.roombooking.booking.repository.RoomSlotSpecification;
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
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

@Slf4j
@Service
@RequiredArgsConstructor
public class RoomSlotGenerationService {

    private static final LocalTime FIRST_START = LocalTime.of(9, 30);
    private static final int SLOTS_PER_DAY = 8;   // hourly slots: the first starts at 9:30, the last starts at 16:30 and ends at 17:30
    private static final int TO_OFFSET_DAYS = 9;
    private static final long RETRY_DELAY_MS = 5 * 60 * 1000;

    private final UniversityClient universityClient;
    private final RoomSlotRepository roomSlotRepository;
    private final BookingRequestRepository bookingRequestRepository;
    private final ContributionRequestRepository contributionRequestRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    // false until one refresh has worked: lets retryIfFailed() try again when the university was down at startup
    private volatile boolean lastRefreshSucceeded = false;

    private record SlotKey(String room, LocalDate day, LocalTime start) {}

    @EventListener(ApplicationReadyEvent.class)   // at the start of the application
    @Scheduled(cron = "0 0 3 * * *")              // every day at 3:00 we refresh
    public synchronized void refresh() {
        LocalDate today = LocalDate.now(clock);
        LocalDate from = today.plusDays(RoomSlotSpecification.MIN_DAYS_AHEAD);   // the first day that can be booked
        LocalDate to = today.plusDays(TO_OFFSET_DAYS);

        List<UniRoom> rooms;
        List<UniTakenTime> taken;
        try {
            rooms = universityClient.getRooms();          // step 1
            taken = universityClient.getTaken(from, to);  // step 2
        } catch (RestClientException e) {
            log.warn("University service unavailable, slots not refreshed: {}", e.getMessage());
            lastRefreshSucceeded = false;
            return;
        }

        if (rooms == null || rooms.isEmpty() || taken == null) {
            log.warn("University service returned no rooms or no timetable, slots not refreshed");
            lastRefreshSucceeded = false;
            return;
        }

        replaceSlots(today, from, to, rooms, taken);
        lastRefreshSucceeded = true;
        log.info("Room slots refreshed for {} to {} ({} rooms)", from, to, rooms.size());
    }

    // if the university service was not reachable, try again every 5 minutes until it works
    @Scheduled(initialDelay = RETRY_DELAY_MS, fixedDelay = RETRY_DELAY_MS)
    public void retryIfFailed() {
        if (!lastRefreshSucceeded) {
            refresh();
        }
    }

    // the HTTP calls are finished here, so the database transaction stays short
    private void replaceSlots(LocalDate today, LocalDate from, LocalDate to,
                              List<UniRoom> rooms, List<UniTakenTime> taken) {
        transactionTemplate.executeWithoutResult(status -> {
            deleteOldSlots(today);
            roomSlotRepository.saveAll(buildSlots(rooms, taken, from, to));  // steps 3-5
        });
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
