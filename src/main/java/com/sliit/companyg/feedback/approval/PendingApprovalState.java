package com.sliit.companyg.feedback.approval;

/**
 * {@link ReportStatus#PENDING_APPROVAL} state: awaiting Dean approval or rejection.
 */
final class PendingApprovalState implements ReportState {

    static final PendingApprovalState INSTANCE = new PendingApprovalState();

    private PendingApprovalState() {
    }

    @Override
    public ReportStatus getStatus() {
        return ReportStatus.PENDING_APPROVAL;
    }

    @Override
    public void approve(Report report, Long reviewerUserId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Approval requires a written comment");
        }
        report.recordReview(reviewerUserId, comment);
        report.transitionTo(ApprovedState.INSTANCE);
    }

    @Override
    public void reject(Report report, Long reviewerUserId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Rejection requires a written comment");
        }
        report.recordReview(reviewerUserId, comment);
        report.transitionTo(RejectedState.INSTANCE);
    }
}
