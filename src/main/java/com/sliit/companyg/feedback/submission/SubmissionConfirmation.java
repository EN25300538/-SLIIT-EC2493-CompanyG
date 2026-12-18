package com.sliit.companyg.feedback.submission;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Immutable confirmation returned to a student after anonymous feedback submission.
 * Contains zero student-identifying information and zero access-code or response IDs.
 */
public final class SubmissionConfirmation {

    private final String message;
    private final String moduleCode;
    private final String moduleName;
    private final String sessionTitle;
    private final LocalDate submittedDate;

    public SubmissionConfirmation(
            String message,
            String moduleCode,
            String moduleName,
            String sessionTitle,
            LocalDate submittedDate) {
        this.message = Objects.requireNonNull(message, "message must not be null");
        this.moduleCode = Objects.requireNonNull(moduleCode, "moduleCode must not be null");
        this.moduleName = Objects.requireNonNull(moduleName, "moduleName must not be null");
        this.sessionTitle = Objects.requireNonNull(sessionTitle, "sessionTitle must not be null");
        this.submittedDate = Objects.requireNonNull(submittedDate, "submittedDate must not be null");
    }

    public String getMessage() {
        return message;
    }

    public String getModuleCode() {
        return moduleCode;
    }

    public String getModuleName() {
        return moduleName;
    }

    public String getSessionTitle() {
        return sessionTitle;
    }

    public LocalDate getSubmittedDate() {
        return submittedDate;
    }
}
