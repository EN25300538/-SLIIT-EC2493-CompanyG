package com.sliit.companyg.feedback.approval;

/**
 * {@link ReportStatus#REJECTED} state: returned to Administrator for correction and resubmission.
 */
final class RejectedState implements ReportState {

    static final RejectedState INSTANCE = new RejectedState();

    private RejectedState() {
    }

    @Override
    public ReportStatus getStatus() {
        return ReportStatus.REJECTED;
    }

    @Override
    public void returnToDraft(Report report) {
        report.clearReview();
        report.transitionTo(DraftState.INSTANCE);
    }

    @Override
    public void submitForApproval(Report report) {
        report.clearReview();
        report.transitionTo(PendingApprovalState.INSTANCE);
    }
}
