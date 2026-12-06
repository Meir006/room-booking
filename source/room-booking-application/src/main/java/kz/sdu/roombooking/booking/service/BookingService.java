package kz.sdu.roombooking.booking.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.repository.BookingRequestRepository;
import kz.sdu.roombooking.booking.repository.RoomSlotRepository;
import kz.sdu.roombooking.booking.repository.RoomSlotSpecification;
import kz.sdu.roombooking.contribution.service.ContributionAutoDeclineService;
import kz.sdu.roombooking.notification.event.BookingResultEvent;
import kz.sdu.roombooking.exception.ActiveRequestExistsException;
import kz.sdu.roombooking.exception.ConflictException;
import kz.sdu.roombooking.exception.ResourceNotFoundException;
import kz.sdu.roombooking.exception.UnauthenticatedException;


import kz.sdu.roombooking.booking.dto.RoomSearchCriteria;
import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.RoomSlot;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {
    private static final int PAGE_SIZE = 6;
    public static final int REQUIRED_CONTRIBUTIONS = 5;
    private static final List<BookingStatus> ACTIVE_STATUSES =
        List.of(BookingStatus.PENDING, BookingStatus.APPROVED);

    private final RoomSlotRepository roomSlotRepository;
    private final BookingRequestRepository bookingRequestRepository;
    private final ContributionAutoDeclineService contributionAutoDeclineService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    private Page<RoomSlot> searchRooms(
        LocalDate date, LocalTime start,
        LocalTime end, String block,
        Integer floor, Pageable page) {

        Specification<RoomSlot> specification = RoomSlotSpecification.searchAvailable(LocalDate.now(clock), date, start,
                end, block, floor);

        return roomSlotRepository.findAll(specification, page);
    }

    @Transactional(readOnly = true)
    public Page<RoomSlot> loadBookingPage(Long userId, RoomSearchCriteria criteria, int page) {
        requireUserWithoutActiveRequest(userId);

        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE);

        return searchRooms(criteria.getDate(), criteria.getStartTime(),
                criteria.getEndTime(), criteria.getBlock(), criteria.getFloor(), pageable);
    }

    @Transactional
    public BookingRequest createBooking(Long roomSlotId, Long userId) {
        requireUserWithoutActiveRequest(userId);

        RoomSlot roomSlot = roomSlotRepository.findById(roomSlotId).orElseThrow(() ->
                new ResourceNotFoundException("Room slot not found " + roomSlotId));

        if (!roomSlot.isFree()){
            throw new ConflictException("Room slot is not free");
        }

        BookingRequest saved = bookingRequestRepository.save(new BookingRequest(roomSlot, userId));
        log.info("Booking request {} for slot {} by user {}", saved.getId(), roomSlotId, userId);

        return saved;
    }

    @Transactional(readOnly = true)
    public BookingRequest bookingStatus(Long requestId, Long userId) {
        requireUserId(userId);

        BookingRequest request = getBookingRequest(requestId);

        if (!request.getUserId().equals(userId)) {
            log.warn("User {} tried to access request {} owned by another user", userId, requestId);
            throw new ResourceNotFoundException("Booking request not found: " + requestId);
        }

        return request;
    }


    @Transactional
    public void addContribution(Long requestId) {
        BookingRequest bookingRequest = getBookingRequest(requestId);

        bookingRequest.addContribution();

        if (bookingRequest.getContributions() >= REQUIRED_CONTRIBUTIONS) {
            RoomSlot slot = bookingRequest.getRoomSlot();

            if (!slot.isFree()) {
                throw new ConflictException("This room slot has already been booked");
            }

            bookingRequest.approve();
            slot.setFree(false);
            if (!LocalDateTime.of(slot.getDate(), slot.getStartTime()).isAfter(LocalDateTime.now(clock))) {
                throw new ConflictException("This room slot has already started.");
            }
            List<BookingRequest> rejected = rejectOtherPendingRequests(slot.getId(), bookingRequest.getId());
            List<Long> closedRequestIds = new ArrayList<>(rejected.stream().map(BookingRequest::getId).toList());
            closedRequestIds.add(bookingRequest.getId());
            // nobody can contribute to these booking requests any more
            contributionAutoDeclineService.declinePendingFor(closedRequestIds);

            // the emails are sent after the commit
            eventPublisher.publishEvent(BookingResultEvent.from(bookingRequest));
            rejected.forEach(request -> eventPublisher.publishEvent(BookingResultEvent.from(request)));
            log.info("booking request {} approved, slot {} taked ", bookingRequest.getId(),slot.getId());
        }
    }

    // returns the requests that were rejected
    private List<BookingRequest> rejectOtherPendingRequests(Long slotId, Long approvedRequestId) {
        List<BookingRequest> others = bookingRequestRepository
                .findByRoomSlotIdAndStatus(slotId, BookingStatus.PENDING)
                .stream()
                .filter(other -> !other.getId().equals(approvedRequestId))
                .toList();

        others.forEach(BookingRequest::reject);
        return others;
    }


    private void requireUserId(Long userId) {
        if (userId == null) {
            throw new UnauthenticatedException();
        }
    }

    private void requireNoActiveRequest(Long userId) {
        getActiveRequest(userId).ifPresent(activeRequest -> {
            throw new ActiveRequestExistsException(activeRequest.getId());
        });
    }

    // the combination used by both "start booking" paths
    private void requireUserWithoutActiveRequest(Long userId) {
        requireUserId(userId);
        requireNoActiveRequest(userId);
    }

    private BookingRequest getBookingRequest(Long requestId) {
        return bookingRequestRepository.findWithRoomSlotById(requestId).orElseThrow(() ->
                new ResourceNotFoundException("Booking request not found: " + requestId));
    }

    private Optional<BookingRequest> getActiveRequest(Long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return bookingRequestRepository
                .findActiveRequests(userId, ACTIVE_STATUSES, now.toLocalDate(), now.toLocalTime())
                .stream()
                .findFirst();
    }

}