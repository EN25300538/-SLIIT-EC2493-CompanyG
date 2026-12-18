package com.sliit.companyg.feedback.domain.exception;


public class ReportNotApprovedException extends RuntimeException {

    public ReportNotApprovedException(String message) {
        super(message);
    }

    public ReportNotApprovedException(String message, Throwable cause) {
        super(message, cause);
    }
}
