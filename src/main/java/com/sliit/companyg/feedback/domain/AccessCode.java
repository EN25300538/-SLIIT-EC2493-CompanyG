package com.sliit.companyg.feedback.domain;

/**
 * Single-use student access code bound to a {@link FeedbackSession}.
 * Enforces Section 8 Anonymity Design: stores no reference to any submitted
 * {@link Response} and no usage timestamp.
 */
public class AccessCode {

    private Long id;
    private Long sessionId;
    private String code;
    private boolean used;

    /**
     * Creates an access code entity with validated session ID and code value.
     *
     * @param id        database identifier (null before persistence)
     * @param sessionId target feedback session ID
     * @param code      unique single-use token
     * @param used      whether the code has already been redeemed
     */
    public AccessCode(Long id, Long sessionId, String code, boolean used) {
        this.id = id;
        setSessionId(sessionId);
        setCode(code);
        this.used = used;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("AccessCode id must be positive");
        }
        this.id = id;
    }

    public Long getSessionId() {
        return sessionId;
    }

    public final void setSessionId(Long sessionId) {
        if (sessionId == null || sessionId <= 0) {
            throw new IllegalArgumentException("sessionId must be positive");
        }
        this.sessionId = sessionId;
    }

    public String getCode() {
        return code;
    }

    public final void setCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Access code must not be blank");
        }
        this.code = code.trim();
    }

    public boolean isUsed() {
        return used;
    }

    public void markUsed() {
        this.used = true;
    }
}
