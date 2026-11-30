package kz.sdu.roombooking.booking.repository;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface BookingRequestRepository extends JpaRepository<BookingRequest, Long> {

    List<BookingRequest> findByRoomSlotIdAndStatus(Long roomSlotId, BookingStatus status);

    @EntityGraph(attributePaths = "roomSlot")
    Optional<BookingRequest> findWithRoomSlotById(Long id);

    @Query("""
            select r from BookingRequest r
            where r.userId = :userId
            and r.status in :statuses
            and (r.roomSlot.date > :today
                or (r.roomSlot.date = :today and r.roomSlot.endTime > :now))
            order by r.id desc
            """)
    List<BookingRequest> findActiveRequests(@Param("userId") Long userId,
                                            @Param("statuses") List<BookingStatus> statuses,
                                            @Param("today") LocalDate today,
                                            @Param("now") LocalTime now);
}
