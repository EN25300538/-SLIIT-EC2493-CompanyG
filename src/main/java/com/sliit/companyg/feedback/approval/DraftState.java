package com.sliit.companyg.feedback.approval;

/**
 * {@link ReportStatus#DRAFT} state: allows submitting a generated report for Dean approval.
 */
final class DraftState implements ReportState {

    static final DraftState INSTANCE = new DraftState();

    private DraftState() {
    }

    @Override
    public ReportStatus getStatus() {
        return ReportStatus.DRAFT;
    }

    @Override
    public void submitForApproval(Report report) {
        report.transitionTo(PendingApprovalState.INSTANCE);
    }
}
