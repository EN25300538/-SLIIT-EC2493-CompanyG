package com.sliit.companyg.feedback.scheduler;

import com.sliit.companyg.feedback.analysis.ScoreService;
import com.sliit.companyg.feedback.analysis.SessionAnalysisSummary;
import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.approval.ReportRepository;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.SessionStatus;
import com.sliit.companyg.feedback.domain.exception.InsufficientResponsesException;
import com.sliit.companyg.feedback.notification.NotificationService;
import com.sliit.companyg.feedback.reporting.ReportFileStorage;
import com.sliit.companyg.feedback.reporting.ReportGenerator;
import com.sliit.companyg.feedback.repository.SessionRepository;
import com.sliit.companyg.feedback.security.AuditLog;
import com.sliit.companyg.feedback.security.AuditLogRepository;
import com.sliit.companyg.feedback.security.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.Objects;
import java.util.Optional;

/**
 * Automatically opens scheduled sessions, closes expired sessions, triggers
 * PDF report generation, and alerts the Administrator if responses fall below
 * the configured anonymity threshold.
 */
@Component
public class SessionScheduler {

    private static final Logger log = LoggerFactory.getLogger(SessionScheduler.class);

    private final SessionRepository sessionRepository;
    private final ScoreService scoreService;
    private final ReportGenerator reportGenerator;
    private final ReportFileStorage reportFileStorage;
    private final ReportRepository reportRepository;
    private final NotificationService notificationService;
    private final AuditLogRepository auditLogRepository;

    private TransactionTemplate transactions;
    @Value("${feedback.scheduler.zone:Asia/Colombo}")
    private String zone = "Asia/Colombo";

    /** Uses one transaction for report metadata and the corresponding audit records. */
    @Autowired
    public void configureTransactions(PlatformTransactionManager manager) {
        transactions = new TransactionTemplate(manager);
    }

    public SessionScheduler(
            SessionRepository sessionRepository,
            ScoreService scoreService,
            ReportGenerator reportGenerator,
            ReportFileStorage reportFileStorage,
            ReportRepository reportRepository,
            NotificationService notificationService,
            AuditLogRepository auditLogRepository) {
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
        this.scoreService = Objects.requireNonNull(scoreService, "scoreService must not be null");
        this.reportGenerator = Objects.requireNonNull(reportGenerator, "reportGenerator must not be null");
        this.reportFileStorage = Objects.requireNonNull(reportFileStorage, "reportFileStorage must not be null");
        this.reportRepository = Objects.requireNonNull(reportRepository, "reportRepository must not be null");
        this.notificationService = Objects.requireNonNull(notificationService, "notificationService must not be null");
        this.auditLogRepository = Objects.requireNonNull(auditLogRepository, "auditLogRepository must not be null");
    }

    /** Polls the date-based feedback windows using a configurable interval. */
    @Scheduled(fixedDelayString = "${feedback.scheduler.delay-ms:60000}",
            initialDelayString = "${feedback.scheduler.initial-delay-ms:1000}")
    public void runScheduledTasks() {
        processScheduledSessions(LocalDate.now(ZoneId.of(zone)));
    }

    /** Opens eligible sessions, closes expired sessions and retries unfinished reports. */
    public synchronized void processScheduledSessions(LocalDate today) {
        Objects.requireNonNull(today, "today must not be null");
        for (FeedbackSession session : sessionRepository.findByStatus(SessionStatus.SCHEDULED)) {
            try {
                if (today.isAfter(session.getCloseDate())) {
                    sessionRepository.updateStatus(session.getId(), SessionStatus.CLOSED);
                } else if (!today.isBefore(session.getOpenDate())) {
                    sessionRepository.updateStatus(session.getId(), SessionStatus.OPEN);
                }
            } catch (RuntimeException ex) {
                log.error("Cannot update scheduled session {}", session.getId(), ex);
            }
        }
        for (FeedbackSession session : sessionRepository.findByStatus(SessionStatus.OPEN)) {
            try {
                if (today.isAfter(session.getCloseDate())) {
                    sessionRepository.updateStatus(session.getId(), SessionStatus.CLOSED);
                }
            } catch (RuntimeException ex) {
                log.error("Cannot close session {}", session.getId(), ex);
            }
        }
        for (FeedbackSession session : sessionRepository.findByStatus(SessionStatus.CLOSED)) {
            try {
                generateReportForClosedSession(session);
            } catch (RuntimeException ex) {
                // Keep the session closed. The next poll retries without reopening it.
                log.error("Report generation failed for session {}; will retry", session.getId(), ex);
            }
        }
    }

    /** Closes the session once; an explicit manual retry also rechecks the threshold. */
    public synchronized Optional<Report> closeAndGenerateReport(Long sessionId) {
        FeedbackSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found: " + sessionId));
        if (session.getStatus() != SessionStatus.CLOSED) {
            sessionRepository.updateStatus(sessionId, SessionStatus.CLOSED);
            session.close();
        }
        return generate(session, true);
    }

    /** Rejects stale/open sessions; serializes automatic and manual generation in one JVM. */
    public synchronized Optional<Report> generateReportForClosedSession(FeedbackSession session) {
        Objects.requireNonNull(session, "session must not be null");
        return generate(session, false);
    }

    /** Returns durable anonymity alerts for the Admin panel (no student data). */
    public java.util.List<AuditLog> getThresholdAlerts() {
        return auditLogRepository.findAll().stream()
                .filter(entry -> "THRESHOLD_NOT_MET".equals(entry.getAction()))
                .toList();
    }

    private Optional<Report> generate(FeedbackSession candidate, boolean manual) {
        FeedbackSession session = sessionRepository.findById(candidate.getId())
                .orElseThrow(() -> new IllegalArgumentException("Session not found"));
        if (session.getStatus() != SessionStatus.CLOSED) {
            throw new IllegalStateException("Only a closed session can produce a report");
        }
        Optional<Report> existing = reportRepository.findBySessionId(session.getId());
        if (existing.isPresent()) return existing;
        String marker = "Session #" + session.getId();
        boolean previouslyNotified = auditLogRepository.findAll().stream().anyMatch(entry ->
                "THRESHOLD_NOT_MET".equals(entry.getAction()) && marker.equals(entry.getDetails()));
        if (!manual && previouslyNotified) return Optional.empty();
        try {
            SessionAnalysisSummary summary = scoreService.analyzeSession(session.getId());
            Report report = Report.draft(session.getId(), null, null);
            // Render the same status that the Dean will see.
            report.submitForApproval();
            byte[] pdf = reportGenerator.generateReport(summary, report);
            reportFileStorage.saveReportVersion(session, report, pdf);
            java.util.function.Supplier<Report> persist = () -> {
                Report saved = reportRepository.save(report);
                auditLogRepository.save(AuditLog.of(null, saved.getId(), "scheduler", UserRole.ADMIN,
                        "REPORT_GENERATED", "DRAFT created for " + marker, null));
                auditLogRepository.save(AuditLog.of(null, saved.getId(), "scheduler", UserRole.ADMIN,
                        "REPORT_SUBMITTED", "DRAFT -> PENDING_APPROVAL", null));
                return saved;
            };
            return Optional.of(transactions == null ? persist.get() : transactions.execute(status -> persist.get()));
        } catch (InsufficientResponsesException ex) {
            // Audit is durable even if the SMTP server is unavailable.
            if (!previouslyNotified) {
                auditLogRepository.save(AuditLog.of(null, null, "scheduler", UserRole.ADMIN,
                        "THRESHOLD_NOT_MET", marker, null));
                try {
                    notificationService.alertAdministrator("Insufficient Responses: " + session.getModule().getCode(),
                            marker + ": " + ex.getMessage());
                } catch (RuntimeException alertFailure) {
                    log.warn("Admin email alert failed for {}", marker, alertFailure);
                }
            }
            return Optional.empty();
        }
    }
}
