package kz.sdu.roombooking.university.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import jakarta.annotation.PreDestroy;
import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.model.RejectionReason;
import kz.sdu.roombooking.booking.model.RoomSlot;
import kz.sdu.roombooking.booking.repository.BookingRequestRepository;
import kz.sdu.roombooking.booking.repository.RoomSlotRepository;
import kz.sdu.roombooking.booking.repository.RoomSlotSpecification;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import kz.sdu.roombooking.contribution.service.ContributionAutoDeclineService;
import kz.sdu.roombooking.notification.event.BookingResultEvent;
import kz.sdu.roombooking.university.UniversityClient;
import kz.sdu.roombooking.university.dto.UniRoom;
import kz.sdu.roombooking.university.dto.UniTakenTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;

@Slf4j
@Service
@RequiredArgsConstructor
public class RoomSlotGenerationService {

    private static final LocalTime FIRST_START = LocalTime.of(9, 30);
    private static final int SLOTS_PER_DAY = 8;   // hourly slots: the first starts at 9:30, the last starts at 16:30 and ends at 17:30
    private static final int TO_OFFSET_DAYS = 9;
    private static final long RETRY_DELAY_MS = 5 * 60 * 1000;
    private static final long EVENT_DEBOUNCE_MS = 2000;

    private final UniversityClient universityClient;
    private final RoomSlotRepository roomSlotRepository;
    private final BookingRequestRepository bookingRequestRepository;
    private final ContributionRequestRepository contributionRequestRepository;
    private final ContributionAutoDeclineService contributionAutoDeclineService;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    // false until one refresh has worked: lets retryIfFailed() try again when the university was down at startup
    private volatile boolean lastRefreshSucceeded = false;

    // university events: many events in a row (a bulk change) lead to one refresh
    private final Object debounceLock = new Object();
    private final ScheduledExecutorService debounceExecutor = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "uni-event-refresh");
        thread.setDaemon(true);
        return thread;
    });
    private ScheduledFuture<?> pendingRefresh;

    private record SlotKey(String room, LocalDate day, LocalTime start) {}

    @EventListener(ApplicationReadyEvent.class)   // at the start of the application
    @Scheduled(cron = "0 0 3 * * *")              // every day at 3:00 we refresh
    public synchronized void refresh() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalDate from = today.plusDays(RoomSlotSpecification.MIN_DAYS_AHEAD);   // the first day that can be booked
        LocalDate to = today.plusDays(TO_OFFSET_DAYS);

        List<UniRoom> rooms;
        List<UniTakenTime> taken;
        try {
            rooms = universityClient.getRooms();          // step 1
            taken = universityClient.getTaken(today, to); // step 2: from today, so slots that are already there are checked too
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

        try {
            applyUniversityData(now, from, to, rooms, taken);
        } catch (DataAccessException e) {
            // for example a student booked a slot at the very moment it was changed: the next try will work
            log.warn("Room slots not refreshed because of a database problem, will retry: {}", e.getMessage());
            lastRefreshSucceeded = false;
            return;
        }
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

    // called when the university says its timetable or rooms changed: refresh in a moment, once for a burst of events
    public void requestRefresh() {
        synchronized (debounceLock) {
            if (pendingRefresh != null) {
                pendingRefresh.cancel(false);
            }
            pendingRefresh = debounceExecutor.schedule(this::refreshAfterUniversityChange,
                    EVENT_DEBOUNCE_MS, TimeUnit.MILLISECONDS);
        }
    }

    private void refreshAfterUniversityChange() {
        try {
            log.info("University reported a change, refreshing room slots");
            universityClient.evictRoomsCache();   // rooms may have changed too
            refresh();
        } catch (RuntimeException e) {
            // never let an exception stop the executor thread
            log.error("Refresh after a university change failed", e);
            lastRefreshSucceeded = false;
        }
    }

    @PreDestroy
    void stopExecutor() {
        debounceExecutor.shutdownNow();
    }

    // the HTTP calls are finished here, so the database transaction stays short
    private void applyUniversityData(LocalDateTime now, LocalDate from, LocalDate to,
                                     List<UniRoom> rooms, List<UniTakenTime> taken) {
        transactionTemplate.executeWithoutResult(status -> {
            deleteOldSlots(now.toLocalDate());
            reconcileExistingSlots(now, to, rooms, taken);
            roomSlotRepository.saveAll(buildSlots(rooms, taken, from, to));  // steps 3-5
        });
    }

    // sequence: dependent ones then dependencies
    private void deleteOldSlots(LocalDate before) {
        contributionRequestRepository.deleteByRoomSlotDateBefore(before);
        bookingRequestRepository.deleteByRoomSlotDateBefore(before);
        roomSlotRepository.deleteByDateBefore(before);
    }

    // slots that are already in the db may have been taken by a new class (or freed by a cancelled one)
    private void reconcileExistingSlots(LocalDateTime now, LocalDate to,
                                        List<UniRoom> rooms, List<UniTakenTime> taken) {
        LocalDate today = now.toLocalDate();
        Set<String> roomCodes = rooms.stream().map(UniRoom::code).collect(Collectors.toSet());

        Map<Long, List<BookingRequest>> requestsBySlot = bookingRequestRepository
                .findAllByRoomSlotDateBetween(today, to).stream()
                .collect(Collectors.groupingBy(request -> request.getRoomSlot().getId()));

        List<RoomSlot> slotsToDelete = new ArrayList<>();
        for (RoomSlot slot : roomSlotRepository.findByDateBetween(today, to)) {
            if (LocalDateTime.of(slot.getDate(), slot.getEndTime()).isBefore(now)) {
                continue;   // already over, nothing to change
            }

            List<BookingRequest> requests = requestsBySlot.getOrDefault(slot.getId(), List.of());
            boolean unavailable = !roomCodes.contains(slot.getRoom())
                    || isTaken(taken, slot.getRoom(), slot.getDate(), slot.getStartTime(), slot.getEndTime());

            if (unavailable) {
                int rejected = rejectOpenRequests(requests);
                if (rejected > 0) {
                    log.info("Slot {} {} {} is no longer available, {} booking request(s) rejected",
                            slot.getRoom(), slot.getDate(), slot.getStartTime(), rejected);
                }
                if (requests.isEmpty()) {
                    slotsToDelete.add(slot);
                } else {
                    slot.setFree(false);   // kept, because the rejected requests still point to it
                }
            } else if (!slot.isFree() && requests.stream().noneMatch(r -> r.getStatus() == BookingStatus.APPROVED)) {
                slot.setFree(true);        // the class that blocked it is gone (a booked slot has an approved request)
            }
        }
        roomSlotRepository.deleteAll(slotsToDelete);
    }

    private int rejectOpenRequests(List<BookingRequest> requests) {
        List<BookingRequest> rejected = new ArrayList<>();
        for (BookingRequest request : requests) {
            if (request.getStatus() != BookingStatus.REJECTED) {   // pending or approved
                request.administrativeReject(RejectionReason.ROOM_UNAVAILABLE);
                rejected.add(request);
            }
        }
        // the unanswered contribution requests of these bookings are declined too
        contributionAutoDeclineService.declinePendingFor(rejected.stream().map(BookingRequest::getId).toList());
        // the students are told by email after the commit
        rejected.forEach(request -> eventPublisher.publishEvent(BookingResultEvent.from(request)));
        return rejected.size();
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
