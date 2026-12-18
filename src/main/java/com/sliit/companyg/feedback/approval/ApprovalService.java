package com.sliit.companyg.feedback.approval;

import com.sliit.companyg.feedback.analysis.ScoreService;
import com.sliit.companyg.feedback.analysis.SessionAnalysisSummary;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.notification.NotificationService;
import com.sliit.companyg.feedback.domain.SessionStatus;
import com.sliit.companyg.feedback.domain.exception.ReportNotApprovedException;
import com.sliit.companyg.feedback.reporting.ReportGenerator;
import com.sliit.companyg.feedback.repository.SessionRepository;
import com.sliit.companyg.feedback.security.AuditLog;
import com.sliit.companyg.feedback.security.AuditLogRepository;
import com.sliit.companyg.feedback.security.AuthService;
import com.sliit.companyg.feedback.security.User;
import com.sliit.companyg.feedback.security.UserRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import com.sliit.companyg.feedback.domain.exception.EmailDeliveryException;
import java.util.function.Supplier;

import java.util.List;
import java.util.Objects;

/**
 * Coordinates Dean approval/rejection transitions, audit logging, and automatic
 * email delivery upon {@link ReportStatus#APPROVED}.
 */
@Service
public class ApprovalService {

    private final ReportRepository reportRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuthService authService;
    private final NotificationService notificationService;
    private final ScoreService scoreService;
    private final SessionRepository sessionRepository;
    private final ReportGenerator reportGenerator;
    private final ReportRevisionStorage revisions;

    private final TransactionTemplate transactions;

    private <T> T commit(Supplier<T> operation) {
        return transactions.execute(status -> operation.get());
    }

    public ApprovalService(
            ReportRepository reportRepository,
            AuditLogRepository auditLogRepository,
            AuthService authService,
            NotificationService notificationService,
            ScoreService scoreService,
            SessionRepository sessionRepository,
            ReportGenerator reportGenerator,
            ReportRevisionStorage revisions,
            PlatformTransactionManager transactionManager) {
        this.reportRepository = Objects.requireNonNull(reportRepository, "reportRepository must not be null");
        this.auditLogRepository = Objects.requireNonNull(auditLogRepository, "auditLogRepository must not be null");
        this.authService = Objects.requireNonNull(authService, "authService must not be null");
        this.notificationService = Objects.requireNonNull(notificationService, "notificationService must not be null");
        this.scoreService = Objects.requireNonNull(scoreService, "scoreService must not be null");
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
        this.reportGenerator = Objects.requireNonNull(reportGenerator, "reportGenerator must not be null");
        this.revisions = Objects.requireNonNull(revisions, "revisions must not be null");
        this.transactions = new TransactionTemplate(transactionManager);
        this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Submits a draft or regenerates a rejected report for Dean approval. */
    public Report submitForApproval(Long reportId, User actor) {
        return submit(reportId, actor, false);
    }

    /** Resubmits a report that the Dean previously rejected. */
    public Report resubmitRejectedReport(Long reportId, User actor) {
        return submit(reportId, actor, true);
    }

    private synchronized Report submit(Long reportId, User actor, boolean rejectedOnly) {
        authService.requireRole(actor, UserRole.ADMIN);
        return commit(() -> {
            Report report = loadReport(reportId);
            ReportStatus previous = report.getStatus();
            if (rejectedOnly && previous != ReportStatus.REJECTED) {
                throw new ReportNotApprovedException("Only rejected reports can be resubmitted");
            }
            report.submitForApproval();
            if (previous == ReportStatus.REJECTED) {
                regeneratePdf(report);
            }
            Report saved = reportRepository.save(report);
            auditLogRepository.save(AuditLog.record(actor, saved.getId(), "REPORT_SUBMITTED",
                    previous + " -> PENDING_APPROVAL"));
            return saved;
        });
    }

    /** Commits approval and audit first; then attempts delivery. */
    public synchronized Report approveReport(Long reportId, User dean, String comment) {
        authService.requireRole(dean, UserRole.DEAN);
        if (comment == null || comment.isBlank()) throw new IllegalArgumentException("Enter an approval comment");
        Report saved = commit(() -> {
            Report report = loadReport(reportId);
            report.approve(dean.getId(), comment);
            report.setReviewerName(dean.getFullName());
            regeneratePdf(report);
            Report approved = reportRepository.save(report);
            auditLogRepository.save(AuditLog.record(dean, approved.getId(), "REPORT_APPROVED",
                    "PENDING_APPROVAL -> APPROVED"));
            return approved;
        });
        try {
            notificationService.sendApprovedReport(saved);
        } catch (EmailDeliveryException ex) {
            // EmailService already stores FAILED and alerts Admin. Approval stays committed.
            throw ex;
        } catch (RuntimeException ex) {
            // Handle unexpected delivery errors without undoing approval.
            commit(() -> {
                saved.setDeliveryStatus(DeliveryStatus.FAILED);
                reportRepository.save(saved);
                auditLogRepository.save(AuditLog.record(dean, saved.getId(), "EMAIL_FAILED", "Unexpected delivery error"));
                return saved;
            });
            try { notificationService.alertAdministrator("Approved report delivery failed", "Report #" + saved.getId()); }
            catch (RuntimeException ignored) { /* failure is already recorded */ }
            throw new EmailDeliveryException("Approved report delivery failed", ex);
        }
        return saved;
    }

    /** Rejects a pending report as Dean with a mandatory comment. */
    public synchronized Report rejectReport(Long reportId, User dean, String comment) {
        authService.requireRole(dean, UserRole.DEAN);
        return commit(() -> {
            Report report = loadReport(reportId);
            report.reject(dean.getId(), comment);
            Report saved = reportRepository.save(report);
            auditLogRepository.save(AuditLog.record(dean, saved.getId(), "REPORT_REJECTED",
                    "PENDING_APPROVAL -> REJECTED. " + saved.getReviewComment()));
            return saved;
        });
    }

    /** Returns all reports currently awaiting Dean review. */
    public List<Report> getPendingReports() {
        return reportRepository.findByStatus(ReportStatus.PENDING_APPROVAL);
    }

    /** Lists reports awaiting correction, with the Dean's reason available to the Administrator. */
    public List<Report> getRejectedReports(User actor) {
        authService.requireRole(actor, UserRole.ADMIN);
        return reportRepository.findByStatus(ReportStatus.REJECTED);
    }

    /** A Dean may preview only a report currently awaiting review. */
    public Report getReportForReview(Long id, User dean) {
        authService.requireRole(dean, UserRole.DEAN);
        Report report = loadReport(id);
        if (report.getStatus() != ReportStatus.PENDING_APPROVAL) {
            throw new IllegalArgumentException("Report is not pending approval");
        }
        return report;
    }

    private Report loadReport(Long reportId) {
        if (reportId == null || reportId <= 0) throw new IllegalArgumentException("reportId must be positive");
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Report not found: " + reportId));
    }

    private void regeneratePdf(Report report) {
        FeedbackSession session = sessionRepository.findById(report.getSessionId())
                .orElseThrow(() -> new IllegalArgumentException("Feedback session not found"));
        if (session.getStatus() != SessionStatus.CLOSED) {
            throw new IllegalStateException("Feedback session must be closed");
        }
        SessionAnalysisSummary summary = scoreService.analyzeSession(report.getSessionId());
        byte[] pdfBytes = reportGenerator.generateReport(summary, report);
        revisions.save(session, report, pdfBytes);
    }
}
