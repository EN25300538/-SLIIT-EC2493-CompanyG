package com.sliit.companyg.feedback.domain.exception;

/**
 * Thrown when an operation (such as email delivery) requires a report to be APPROVED,
 * or when an invalid state transition is attempted in the approval workflow.
 */
public class ReportNotApprovedException extends RuntimeException {

    public ReportNotApprovedException(String message) {
        super(message);
    }

    public ReportNotApprovedException(String message, Throwable cause) {
        super(message, cause);
    }
}
