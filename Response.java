package com.sliit.companyg.feedback.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable value object representing an anonymous student feedback submission.
 * Enforces Section 8 Anonymity Design: stores a random UUID, the session ID,
 * an optional date-only submission date (never a high-precision timestamp),
 * and an unmodifiable list of {@link Answer} objects. Zero student, device,
 * IP, or access-code references are permitted.
 */
public final class Response {

    private final String id;
    private final Long sessionId;
    private final LocalDate submissionDate;
    private final List<Answer> answers;

    private Response(String id, Long sessionId, LocalDate submissionDate, List<Answer> answers) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Response id must not be blank");
        }
        if (sessionId == null || sessionId <= 0) {
            throw new IllegalArgumentException("sessionId must be a positive non-null ID");
        }
        if (answers == null || answers.isEmpty()) {
            throw new IllegalArgumentException("Response must contain at least one answer");
        }
        this.id = id.trim();
        this.sessionId = sessionId;
        this.submissionDate = submissionDate;
        this.answers = List.copyOf(answers);
    }

    /**
     * Creates a new anonymous response with a freshly generated UUID and the current date.
     *
     * @param sessionId feedback session identifier
     * @param answers   submitted answers
     * @return immutable {@link Response}
     */
    public static Response anonymous(Long sessionId, List<Answer> answers) {
        return new Response(UUID.randomUUID().toString(), sessionId, LocalDate.now(), answers);
    }

    /**
     * Reconstructs an existing immutable response from persistence storage.
     *
     * @param id             non-sequential response UUID
     * @param sessionId      feedback session identifier
     * @param submissionDate optional date-only submission date
     * @param answers        unmodifiable list of answers
     * @return immutable {@link Response}
     */
    public static Response of(String id, Long sessionId, LocalDate submissionDate, List<Answer> answers) {
        return new Response(id, sessionId, submissionDate, answers);
    }

    public String getId() {
        return id;
    }

    public Long getSessionId() {
        return sessionId;
    }

    public LocalDate getSubmissionDate() {
        return submissionDate;
    }

    public List<Answer> getAnswers() {
        return answers;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Response other)) {
            return false;
        }
        return Objects.equals(id, other.id)
                && Objects.equals(sessionId, other.sessionId)
                && Objects.equals(submissionDate, other.submissionDate)
                && Objects.equals(answers, other.answers);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, sessionId, submissionDate, answers);
    }

    @Override
    public String toString() {
        return "Response{" +
                "id='" + id + '\'' +
                ", sessionId=" + sessionId +
                ", submissionDate=" + submissionDate +
                ", answerCount=" + answers.size() +
                '}';
    }
}
