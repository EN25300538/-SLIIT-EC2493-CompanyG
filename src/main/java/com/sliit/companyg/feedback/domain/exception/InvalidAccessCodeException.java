package com.sliit.companyg.feedback.domain.exception;

/**
 * Thrown when an entered access code is missing, malformed, unknown,
 * or does not belong to the requested feedback session.
 */
public class InvalidAccessCodeException extends RuntimeException {

    /**
     * Creates a new exception with the given detail message.
     *
     * @param message explanation of why the access code is invalid
     */
    public InvalidAccessCodeException(String message) {
        super(message);
    }

    /**
     * Creates a new exception with a detail message and underlying cause.
     *
     * @param message explanation of why the access code is invalid
     * @param cause   root cause
     */
    public InvalidAccessCodeException(String message, Throwable cause) {
        super(message, cause);
    }
}
