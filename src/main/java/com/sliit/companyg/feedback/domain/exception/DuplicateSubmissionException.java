package com.sliit.companyg.feedback.domain.exception;

/**
 * Thrown when a student attempts to submit feedback using an access code
 * that has already been redeemed for a session.
 */
public class DuplicateSubmissionException extends RuntimeException {

    /**
     * Creates a new exception with the given detail message.
     *
     * @param message explanation of the duplicate submission error
     */
    public DuplicateSubmissionException(String message) {
        super(message);
    }

    /**
     * Creates a new exception with a detail message and underlying cause.
     *
     * @param message explanation of the duplicate submission error
     * @param cause   root cause
     */
    public DuplicateSubmissionException(String message, Throwable cause) {
        super(message, cause);
    }
}
