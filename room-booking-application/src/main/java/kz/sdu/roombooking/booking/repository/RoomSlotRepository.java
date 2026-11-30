package kz.sdu.roombooking.booking.repository;

import kz.sdu.roombooking.booking.model.RoomSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface RoomSlotRepository extends
        JpaRepository<RoomSlot, Long>,
        JpaSpecificationExecutor<RoomSlot> {
    List<RoomSlot> findByDateBetween(LocalDate from, LocalDate to);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from RoomSlot s where s.date < :date")
    void deleteByDateBefore(@Param("date") LocalDate date);
}