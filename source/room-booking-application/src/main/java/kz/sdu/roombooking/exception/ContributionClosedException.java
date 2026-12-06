package kz.sdu.roombooking.exception;

public class ContributionClosedException extends RuntimeException {

    private final Long contributionId;

    public ContributionClosedException(Long contributionId, String message) {
        super(message);
        this.contributionId = contributionId;
    }

    public Long getContributionId() {
        return contributionId;
    }
}