package com.sliit.companyg.feedback.domain;

/**
 * Lifecycle status of a feedback collection session.
 */
public enum SessionStatus {
    /** Configured for a future open date; submissions not yet accepted. */
    SCHEDULED,
    /** Actively accepting anonymous student submissions. */
    OPEN,
    /** Closed for submissions and ready for analysis/reporting. */
    CLOSED
}
