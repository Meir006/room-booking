package kz.sdu.roombooking.booking.repository;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingRequestRepository extends JpaRepository<BookingRequest, Long> {
    Optional<BookingRequest> findFirstByUserIdAndStatus(Long userId, BookingStatus status);

    List<BookingRequest> findByRoomSlotIdAndStatus(Long roomSlotId, BookingStatus status);

    Optional<BookingRequest> findFirstByUserIdAndStatus(String userId, BookingStatus status);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BookingRequest b where b.roomSlot.id in " +
            "(select s.id from RoomSlot s where s.date < :date)")
    void deleteByRoomSlotDateBefore(@Param("date") LocalDate date);
}
