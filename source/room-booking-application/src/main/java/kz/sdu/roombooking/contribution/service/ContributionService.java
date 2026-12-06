package kz.sdu.roombooking.contribution.service;

import java.util.List;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kz.sdu.roombooking.booking.model.BookingRequest;
import kz.sdu.roombooking.booking.model.BookingStatus;
import kz.sdu.roombooking.booking.service.BookingService;
import kz.sdu.roombooking.contribution.model.ContributionRequest;
import kz.sdu.roombooking.contribution.model.ContributionStatus;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import kz.sdu.roombooking.exception.ActiveContributionExistsException;
import kz.sdu.roombooking.exception.ContributionClosedException;
import kz.sdu.roombooking.exception.ContributionNotAllowedException;
import kz.sdu.roombooking.exception.ResourceNotFoundException;
import kz.sdu.roombooking.exception.UnauthenticatedException;
import kz.sdu.roombooking.notification.event.ContributionRequestedEvent;
import kz.sdu.roombooking.university.UniversityClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.RestClientException;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContributionService {
    private static final int PAGE_SIZE = 6;

    private final ContributionRequestRepository contributionRequestRepository;
    private final BookingService bookingService;
    private final UniversityClient universityClient;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public Page<ContributionRequest> loadContributionPage(Long userId, int page) {
        requireUserWithoutActiveContribution(userId);

        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));

        return contributionRequestRepository.findAllByReceiverId(userId, pageable);
    }

    @Transactional
    public ContributionRequest sendRequest(Long bookingRequestId, Long senderId,
                                           Long receiverId, String message) {
        requireUserId(senderId);

        // also checks that the booking request belongs to the sender
        BookingRequest bookingRequest = bookingService.bookingStatus(bookingRequestId, senderId);

        if (bookingRequest.getStatus() != BookingStatus.PENDING) {
            throw new ContributionNotAllowedException(bookingRequestId, "This booking request is no longer open.");
        }
        if (receiverId.equals(senderId)) {
            throw new ContributionNotAllowedException(bookingRequestId, "You cannot ask yourself to contribute.");
        }
        if (contributionRequestRepository.existsByBookingRequestIdAndReceiverId(bookingRequestId, receiverId)) {
            throw new ContributionNotAllowedException(bookingRequestId, "You already asked this student.");
        }

        String text = message == null ? "" : message.strip();
        if (text.isEmpty() || text.length() > ContributionRequest.MESSAGE_MAX_LENGTH) {
            throw new ContributionNotAllowedException(bookingRequestId,
                    "The message must be between 1 and " + ContributionRequest.MESSAGE_MAX_LENGTH + " characters.");
        }

        requireRealStudent(bookingRequestId, receiverId);

        ContributionRequest saved = contributionRequestRepository.save(
                new ContributionRequest(bookingRequest, senderId, receiverId, text));
        log.info("User {} sent contribution request {} to user {} for booking {}",
                senderId, saved.getId(), receiverId, bookingRequestId);
        eventPublisher.publishEvent(ContributionRequestedEvent.from(saved));   // the email is sent after the commit

        return saved;
    }

    @Transactional(readOnly = true)
    public ContributionRequest contributionStatus(Long contributionId, Long userId) {
        requireUserId(userId);

        return getForReceiver(contributionId, userId);
    }

    @Transactional
    public int accept(Long contributionId, Long userId) {
        requireUserId(userId);

        ContributionRequest contribution = getForReceiver(contributionId, userId);
        BookingRequest bookingRequest = contribution.getBookingRequest();

        if (bookingRequest.getStatus() != BookingStatus.PENDING) {
            throw new ContributionClosedException(contributionId, "This booking request is no longer open.");
        }
        contribution.requirePending();
        requireNoActiveContribution(userId);

        contribution.accept();
        bookingService.addContribution(bookingRequest.getId());
        log.info("User {} accepted contribution {}", userId, contributionId);

        // still contributing to an open booking: this student cannot take other requests
        if (bookingRequest.getStatus() == BookingStatus.PENDING) {
            return declineOtherPending(userId, contributionId);
        }
        return 0;
    }

    private int declineOtherPending(Long userId, Long acceptedId) {
        List<ContributionRequest> others = contributionRequestRepository
                .findAllByReceiverIdAndStatus(userId, ContributionStatus.PENDING)
                .stream()
                .filter(other -> !other.getId().equals(acceptedId))
                .toList();

        others.forEach(ContributionRequest::decline);
        log.info("User {} auto-declined {} other pending contribution requests", userId, others.size());
        return others.size();
    }

    @Transactional(readOnly = true)
    private Optional<ContributionRequest> getActiveContribution(Long userId) {
        return contributionRequestRepository.findFirstByReceiverIdAndStatusAndBookingRequestStatus(
                userId, ContributionStatus.ACCEPTED, BookingStatus.PENDING);
    }

    @Transactional
    public void decline(Long contributionId, Long userId) {
        requireUserId(userId);

        getForReceiver(contributionId, userId).decline();
        log.info("User {} declined contribution {}", userId, contributionId);
    }

    private ContributionRequest getForReceiver(Long contributionId, Long userId) {
        ContributionRequest contribution = contributionRequestRepository.findWithBookingById(contributionId)
                .orElseThrow(() -> new ResourceNotFoundException("Contribution request not found: " + contributionId));

        if (!contribution.isReceivedBy(userId)) {
            log.warn("User {} tried to access contribution {} addressed to another person", userId, contributionId);
            throw new ResourceNotFoundException("Contribution request not found: " + contributionId);
        }

        return contribution;
    }

    private void requireUserId(Long userId) {
        if (userId == null) {
            throw new UnauthenticatedException();
        }
    }

    private void requireNoActiveContribution(Long userId) {
        getActiveContribution(userId).ifPresent(active -> {
            throw new ActiveContributionExistsException(active.getId());
        });
    }

    private void requireUserWithoutActiveContribution(Long userId) {
        requireUserId(userId);
        requireNoActiveContribution(userId);
    }

    // the recipient must be a student the university knows
    private void requireRealStudent(Long bookingRequestId, Long receiverId) {
        boolean exists;
        try {
            exists = universityClient.studentExists(String.valueOf(receiverId));
        } catch (RestClientException e) {
            log.warn("University service unavailable while checking student {}: {}", receiverId, e.getMessage());
            throw new ContributionNotAllowedException(bookingRequestId,
                    "University service is unavailable. Please try again later.");
        }
        if (!exists) {
            throw new ContributionNotAllowedException(bookingRequestId, "No student with this ID was found.");
        }
    }
}
