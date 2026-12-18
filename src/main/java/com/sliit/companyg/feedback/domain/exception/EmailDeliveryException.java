package com.sliit.companyg.feedback.domain.exception;

/**
 * Thrown when sending an approved feedback report email fails after all configured retries.
 */
public class EmailDeliveryException extends RuntimeException {

    public EmailDeliveryException(String message) {
        super(message);
    }

    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
