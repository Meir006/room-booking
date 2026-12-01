package kz.sdu.roombooking.exception;

public class ActiveContributionExistsException extends RuntimeException {

    private final Long contributionId;

    public ActiveContributionExistsException(Long contributionId) {
        super("You are already contributing to another booking request.");
        this.contributionId = contributionId;
    }

    public Long getContributionId() {
        return contributionId;
    }
}