package com.sliit.companyg.feedback.reporting;

/**
 * Thrown when generating or storing a feedback report fails.
 */
public class ReportGenerationException extends RuntimeException {

    public ReportGenerationException(String message) {
        super(message);
    }

    public ReportGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
