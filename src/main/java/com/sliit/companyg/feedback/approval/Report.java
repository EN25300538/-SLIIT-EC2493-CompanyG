package com.sliit.companyg.feedback.approval;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Feedback report entity participating in the approval State Pattern
 * ({@code DRAFT -> PENDING_APPROVAL -> APPROVED / REJECTED}).
 */
public class Report {

    private Long id;
    private Long sessionId;
    private ReportState state;
    private String filePath;
    private String fileName;
    private Long reviewedBy;
    private String reviewerName; // Used while rendering the approved PDF.
    private String reviewComment;
    private LocalDateTime reviewedAt;
    private DeliveryStatus deliveryStatus;
    private int deliveryAttempts;
    private LocalDateTime createdAt;

    public Report(
            Long id,
            Long sessionId,
            ReportStatus status,
            String filePath,
            String fileName,
            Long reviewedBy,
            String reviewComment,
            LocalDateTime reviewedAt,
            DeliveryStatus deliveryStatus,
            int deliveryAttempts,
            LocalDateTime createdAt) {
        if (sessionId == null || sessionId <= 0) {
            throw new IllegalArgumentException("sessionId must be positive");
        }
        this.id = id;
        this.sessionId = sessionId;
        this.state = stateFor(Objects.requireNonNull(status, "status must not be null"));
        this.filePath = filePath;
        this.fileName = fileName;
        this.reviewedBy = reviewedBy;
        this.reviewComment = reviewComment;
        this.reviewedAt = reviewedAt;
        this.deliveryStatus = deliveryStatus == null ? DeliveryStatus.PENDING : deliveryStatus;
        this.deliveryAttempts = Math.max(0, deliveryAttempts);
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    /** Creates a new report in {@link ReportStatus#DRAFT} state. */
    public static Report draft(Long sessionId, String filePath, String fileName) {
        return new Report(
                null, sessionId, ReportStatus.DRAFT, filePath, fileName,
                null, null, null, DeliveryStatus.PENDING, 0, LocalDateTime.now());
    }

    public void submitForApproval() {
        state.submitForApproval(this);
    }

    public void approve(Long reviewerUserId, String comment) {
        state.approve(this, reviewerUserId, comment);
    }

    public void reject(Long reviewerUserId, String comment) {
        state.reject(this, reviewerUserId, comment);
    }

    public void returnToDraft() {
        state.returnToDraft(this);
    }

    void transitionTo(ReportState nextState) {
        this.state = Objects.requireNonNull(nextState, "nextState must not be null");
    }

    void recordReview(Long reviewerUserId, String comment) {
        if (reviewerUserId == null || reviewerUserId <= 0) {
            throw new IllegalArgumentException("reviewerUserId must be positive");
        }
        this.reviewedBy = reviewerUserId;
        this.reviewComment = comment == null ? null : comment.trim();
        this.reviewedAt = LocalDateTime.now();
    }

    /** Clears the previous decision on resubmission; the audit trail is retained. */
    void clearReview() {
        reviewedBy = null;
        reviewerName = null;
        reviewComment = null;
        reviewedAt = null;
    }

    public String getReviewerName() { return reviewerName; }
    public void setReviewerName(String name) { this.reviewerName = name; }

    private static ReportState stateFor(ReportStatus status) {
        return switch (status) {
            case DRAFT -> DraftState.INSTANCE;
            case PENDING_APPROVAL -> PendingApprovalState.INSTANCE;
            case APPROVED -> ApprovedState.INSTANCE;
            case REJECTED -> RejectedState.INSTANCE;
        };
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSessionId() {
        return sessionId;
    }

    public ReportStatus getStatus() {
        return state.getStatus();
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public Long getReviewedBy() {
        return reviewedBy;
    }

    public String getReviewComment() {
        return reviewComment;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public DeliveryStatus getDeliveryStatus() {
        return deliveryStatus;
    }

    public void setDeliveryStatus(DeliveryStatus deliveryStatus) {
        this.deliveryStatus = Objects.requireNonNull(deliveryStatus, "deliveryStatus must not be null");
    }

    public int getDeliveryAttempts() {
        return deliveryAttempts;
    }

    public void incrementDeliveryAttempts() {
        this.deliveryAttempts++;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
