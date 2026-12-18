package com.sliit.companyg.feedback.domain.exception;

/**
 * Thrown when report generation or analysis is attempted for a session whose
 * response count is below the configured minimum-response anonymity threshold.
 */
public class InsufficientResponsesException extends RuntimeException {

    private final int actualResponses;
    private final int minimumRequired;

    /**
     * Creates a new exception with a detail message and threshold counts.
     *
     * @param message         explanation of the threshold violation
     * @param actualResponses number of responses recorded
     * @param minimumRequired configured minimum responses required
     */
    public InsufficientResponsesException(String message, int actualResponses, int minimumRequired) {
        super(message);
        this.actualResponses = actualResponses;
        this.minimumRequired = minimumRequired;
    }

    /**
     * Returns the actual number of responses recorded for the session.
     *
     * @return actual response count
     */
    public int getActualResponses() {
        return actualResponses;
    }

    /**
     * Returns the configured minimum response threshold required for anonymity.
     *
     * @return minimum required response count
     */
    public int getMinimumRequired() {
        return minimumRequired;
    }
}
