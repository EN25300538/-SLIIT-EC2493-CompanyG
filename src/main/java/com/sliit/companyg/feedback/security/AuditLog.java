package com.sliit.companyg.feedback.security;

import java.time.LocalDateTime;
import java.util.Objects;


public final class AuditLog {

    private final Long id;
    private final Long reportId;
    private final String actorUsername;
    private final UserRole actorRole;
    private final String action;
    private final String details;
    private final LocalDateTime occurredAt;

    private AuditLog(
            Long id,
            Long reportId,
            String actorUsername,
            UserRole actorRole,
            String action,
            String details,
            LocalDateTime occurredAt) {
        if (actorUsername == null || actorUsername.isBlank()) {
            throw new IllegalArgumentException("actorUsername must not be blank");
        }
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("action must not be blank");
        }
        this.id = id;
        this.reportId = reportId;
        this.actorUsername = actorUsername.trim().toLowerCase();
        this.actorRole = Objects.requireNonNull(actorRole, "actorRole must not be null");
        this.action = action.trim();
        this.details = details == null ? null : details.trim();
        this.occurredAt = occurredAt == null ? LocalDateTime.now() : occurredAt;
    }
    
    public static AuditLog record(User actor, Long reportId, String action, String details) {
        Objects.requireNonNull(actor, "actor must not be null");
        return new AuditLog(
                null,
                reportId,
                actor.getUsername(),
                actor.getRole(),
                action,
                details,
                LocalDateTime.now());
    }


    public static AuditLog of(
            Long id,
            Long reportId,
            String actorUsername,
            UserRole actorRole,
            String action,
            String details,
            LocalDateTime occurredAt) {
        return new AuditLog(id, reportId, actorUsername, actorRole, action, details, occurredAt);
    }

    public Long getId() {
        return id;
    }

    public Long getReportId() {
        return reportId;
    }

    public String getActorUsername() {
        return actorUsername;
    }

    public UserRole getActorRole() {
        return actorRole;
    }

    public String getAction() {
        return action;
    }

    public String getDetails() {
        return details;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}
