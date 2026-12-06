package kz.sdu.roombooking.contribution.service;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kz.sdu.roombooking.contribution.model.ContributionRequest;
import kz.sdu.roombooking.contribution.model.ContributionStatus;
import kz.sdu.roombooking.contribution.repository.ContributionRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// Called whenever booking requests stop being open (approved, rejected because another
// request won the slot, or rejected because the room became unavailable).
// Contribution requests that nobody answered are declined, so they do not stay PENDING forever.
// Accepted contributions are kept as they are: they are the history of who contributed.
@Slf4j
@Service
@RequiredArgsConstructor
public class ContributionAutoDeclineService {

    private final ContributionRequestRepository contributionRequestRepository;

    // joins the transaction of the caller, so the booking and its contributions change together
    @Transactional
    public int declinePendingFor(Collection<Long> bookingRequestIds) {
        if (bookingRequestIds == null || bookingRequestIds.isEmpty()) {
            return 0;
        }

        List<ContributionRequest> pending = contributionRequestRepository
                .findAllByBookingRequestIdInAndStatus(bookingRequestIds, ContributionStatus.PENDING)
                .stream()
                // a contribution accepted a moment ago in this same transaction must not be declined
                .filter(contribution -> contribution.getStatus() == ContributionStatus.PENDING)
                .toList();

        pending.forEach(ContributionRequest::decline);

        if (!pending.isEmpty()) {
            log.info("Auto-declined {} pending contribution request(s) of {} closed booking request(s)",
                    pending.size(), bookingRequestIds.size());
        }
        return pending.size();
    }
}
