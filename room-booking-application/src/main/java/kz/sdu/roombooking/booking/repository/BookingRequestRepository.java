package kz.sdu.roombooking.booking.repository;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingRequestRepository extends JpaRepository<BookingRequest, Long> {
    Optional<BookingRequest> findFirstByUserIdAndStatus(Long userId, BookingStatus status);

    List<BookingRequest> findByRoomSlotIdAndStatus(Long roomSlotId, BookingStatus status);

    @EntityGraph(attributePaths = "roomSlot")
    Optional<BookingRequest> findWithRoomSlotById(Long id);
}
