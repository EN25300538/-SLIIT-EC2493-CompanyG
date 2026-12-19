package com.sliit.companyg.feedback.domain;

/**
 * Supported question types in a student feedback form.
 */
public enum QuestionType {
    /** Numeric rating scale (typically 1 to 5). */
    RATING,
    /** Single-selection multiple choice from configured options. */
    MULTIPLE_CHOICE,
    /** Free-text comment response. */
    TEXT
}
