package com.sliit.companyg.feedback.approval;

/**
 * {@link ReportStatus#APPROVED} state: approved by the Dean and eligible for LIC email delivery.
 */
final class ApprovedState implements ReportState {

    static final ApprovedState INSTANCE = new ApprovedState();

    private ApprovedState() {
    }

    @Override
    public ReportStatus getStatus() {
        return ReportStatus.APPROVED;
    }
}
