package kz.sdu.roombooking.contribution.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.contribution.model.ContributionRequest;
import kz.sdu.roombooking.contribution.model.ContributionStatus;

public interface ContributionRequestRepository extends JpaRepository<ContributionRequest, Long> {

    @EntityGraph(attributePaths = {"bookingRequest", "bookingRequest.roomSlot"})
    Page<ContributionRequest> findAllByReceiverId(Long receiverId, Pageable pageable);

    @EntityGraph(attributePaths = {"bookingRequest", "bookingRequest.roomSlot"})
    Optional<ContributionRequest> findWithBookingById(Long id);

    boolean existsByBookingRequestIdAndReceiverId(Long bookingRequestId, Long receiverId);

    Optional<ContributionRequest> findFirstByReceiverIdAndStatusAndBookingRequestStatus(
        Long receiverId, ContributionStatus status, BookingStatus bookingStatus);
        
    List<ContributionRequest> findAllByReceiverIdAndStatus(Long receiverId, ContributionStatus status);
}