package kz.sdu.roombooking.contribution.service;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.service.BookingService;
import kz.sdu.roombooking.contribution.model.ContributionRequest;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import kz.sdu.roombooking.exception.ResourceNotFoundException;
import kz.sdu.roombooking.exception.UnauthenticatedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContributionService {
    private final ContributionRequestRepository contributionRequestRepository;
    private final BookingService bookingService;


    @Transactional(readOnly = true)
    public List<ContributionRequest> getContributionRequests(Long userId) {
        return contributionRequestRepository.findAllByReceiverId(userId);
    }

    @Transactional
    public void accept(Long contributionId, Long userId) {
        ContributionRequest request = getForReceiver(contributionId, userId);

        request.accept();
        bookingService.addContribution(request.getBookingRequest().getId());
        log.info("User {} accepted contribution {}",userId , contributionId);
    }

    @Transactional
    public void decline(Long contributionId, Long userId) {

        getForReceiver(contributionId, userId).decline();
        log.info("User {} declined contribution {}",userId , contributionId);
    }

    private ContributionRequest getForReceiver(Long contributionId, Long userId) {
        ContributionRequest request = contributionRequestRepository.findById(contributionId)
                .orElseThrow(() -> new ResourceNotFoundException("Contribution request not found: " + contributionId));

        if (!request.isReceivedBy(userId)) {
            log.warn("User {} tried to access contribution {} addressed to another person", userId , contributionId);
            throw new ResourceNotFoundException("Contribution request not found: " + contributionId);
        }
        return request;
    }

    @Transactional
    public ContributionRequest sendRequest(Long bookingRequestId, Long senderId,
                                           Long receiverId, String message) {
        requireUserId(senderId);
        requireUserId(receiverId);

        BookingRequest bookingRequest = bookingService.bookingStatus(bookingRequestId, senderId);

        ContributionRequest saved = contributionRequestRepository.save(new ContributionRequest(bookingRequest, senderId, receiverId, message));

        log.info("User {} sent contribution request {} to user {} for booking {}",senderId , saved.getId(), receiverId,bookingRequestId);

        return saved;
    }

    private void requireUserId(Long userId) {
        if (userId == null) {
            throw new UnauthenticatedException();
        }
    }

}
