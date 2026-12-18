package com.sliit.companyg.feedback.approval;

import com.sliit.companyg.feedback.domain.exception.ReportNotApprovedException;

/**
 * State pattern contract governing {@link Report} approval workflow transitions.
 */
public interface ReportState {

    ReportStatus getStatus();

    default void submitForApproval(Report report) {
        throw new ReportNotApprovedException("Cannot submit report for approval from state " + getStatus());
    }

    default void approve(Report report, Long reviewerUserId, String comment) {
        throw new ReportNotApprovedException("Cannot approve report from state " + getStatus());
    }

    default void reject(Report report, Long reviewerUserId, String comment) {
        throw new ReportNotApprovedException("Cannot reject report from state " + getStatus());
    }

    default void returnToDraft(Report report) {
        throw new ReportNotApprovedException("Cannot return report to draft from state " + getStatus());
    }
}
