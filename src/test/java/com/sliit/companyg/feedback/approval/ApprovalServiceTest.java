package com.sliit.companyg.feedback.approval;

import com.sliit.companyg.feedback.analysis.CommentAnalyzer;
import com.sliit.companyg.feedback.analysis.ScoreService;
import com.sliit.companyg.feedback.analysis.StatisticsCalculator;
import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.exception.ReportNotApprovedException;
import com.sliit.companyg.feedback.notification.NotificationService;
import com.sliit.companyg.feedback.reporting.ReportFileStorage;
import com.sliit.companyg.feedback.reporting.ReportGenerator;
import com.sliit.companyg.feedback.repository.JdbcQuestionRepository;
import com.sliit.companyg.feedback.repository.JdbcResponseRepository;
import com.sliit.companyg.feedback.repository.JdbcSessionRepository;
import com.sliit.companyg.feedback.repository.QuestionRepository;
import com.sliit.companyg.feedback.repository.ResponseRepository;
import com.sliit.companyg.feedback.repository.SessionRepository;
import com.sliit.companyg.feedback.security.AuditLogRepository;
import com.sliit.companyg.feedback.security.AuthService;
import com.sliit.companyg.feedback.security.JdbcAuditLogRepository;
import com.sliit.companyg.feedback.security.JdbcUserRepository;
import com.sliit.companyg.feedback.security.PasswordHasher;
import com.sliit.companyg.feedback.security.User;
import com.sliit.companyg.feedback.security.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Path;
import java.nio.file.Files;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ApprovalServiceTest {

    private JdbcTemplate jdbc;
    private ReportRepository reportRepository;
    private AuditLogRepository auditLogRepository;
    private AuthService authService;
    private ApprovalService approvalService;
    private AtomicInteger sentNotifications;
    private boolean failDelivery;
    private AtomicReference<ReportStatus> generatedReportStatus;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        Path dbFile = tempDir.resolve("approval-test.db");
        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.enforceForeignKeys(true);
        SQLiteDataSource ds = new SQLiteDataSource(sqliteConfig);
        ds.setUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());
        AppConfig.initializeWithSeedData(ds);

        jdbc = new JdbcTemplate(ds);
        UserRepository userRepo = new JdbcUserRepository(jdbc);
        auditLogRepository = new JdbcAuditLogRepository(jdbc);
        authService = new AuthService(userRepo, new PasswordHasher(), auditLogRepository);
        reportRepository = new JdbcReportRepository(jdbc);

        AppConfig appConfig = new AppConfig(
                dbFile.toString(), 5, tempDir.resolve("reports").toString(),
                "localhost", 1025, "", "", "noreply-feedback@sliit.lk", false, false, 3);
        QuestionRepository questionRepository = new JdbcQuestionRepository(jdbc);
        SessionRepository sessionRepository = new JdbcSessionRepository(jdbc, questionRepository);
        ResponseRepository responseRepository = new JdbcResponseRepository(jdbc);
        ScoreService scoreService = new ScoreService(
                sessionRepository, responseRepository, appConfig, new StatisticsCalculator(), new CommentAnalyzer());
        generatedReportStatus = new AtomicReference<>();
        ReportGenerator reportGenerator = (summary, report) -> {
            generatedReportStatus.set(report.getStatus());
            return new byte[]{1, 2, 3};
        };
        ReportFileStorage reportFileStorage = new ReportFileStorage(appConfig);

        sentNotifications = new AtomicInteger(0);
        NotificationService mockNotification = new NotificationService() {
            @Override
            public void sendApprovedReport(Report report) {
                assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
                assertEquals(ReportStatus.APPROVED, reportRepository.findById(report.getId()).orElseThrow().getStatus());
                sentNotifications.incrementAndGet();
                if (failDelivery) {
                    report.setDeliveryStatus(DeliveryStatus.FAILED);
                    reportRepository.save(report);
                    throw new com.sliit.companyg.feedback.domain.exception.EmailDeliveryException("Test SMTP failure");
                }
            }

            @Override
            public void alertAdministrator(String subject, String message) {
            }
        };
        approvalService = new ApprovalService(
                reportRepository, auditLogRepository, authService, mockNotification,
                scoreService, sessionRepository, reportGenerator,
                new ReportRevisionStorage(appConfig, reportFileStorage), new DataSourceTransactionManager(ds));
    }

    @Test
    void statePatternEnforcesValidTransitionsAndRejectsInvalidOnes() {
        Report report = Report.draft(1L, "/tmp/r.pdf", "r.pdf");
        assertEquals(ReportStatus.DRAFT, report.getStatus());
        assertThrows(ReportNotApprovedException.class, () -> report.approve(2L, "ok"));

        report.submitForApproval();
        assertEquals(ReportStatus.PENDING_APPROVAL, report.getStatus());
        assertThrows(IllegalArgumentException.class, () -> report.reject(2L, "   "));

        report.reject(2L, "Missing methodology note");
        assertEquals(ReportStatus.REJECTED, report.getStatus());

        report.returnToDraft();
        assertEquals(ReportStatus.DRAFT, report.getStatus());
    }

    @Test
    void deanCanApproveAndRejectPendingReportsWithAuditLogging() {
        User admin = authService.authenticate("admin", "Admin@2026");
        User dean = authService.authenticate("dean", "Dean@2026");

        Report r1 = reportRepository.save(Report.draft(1L, "/tmp/ec2493.pdf", "ec2493.pdf"));
        approvalService.submitForApproval(r1.getId(), admin);
        assertEquals(1, approvalService.getPendingReports().size());

        // Admin cannot approve
        assertThrows(SecurityException.class, () -> approvalService.approveReport(r1.getId(), admin, "ok"));

        Report approved = approvalService.approveReport(r1.getId(), dean, "Looks good");
        assertEquals(ReportStatus.APPROVED, approved.getStatus());
        assertEquals(ReportStatus.APPROVED, generatedReportStatus.get());
        assertNotNull(approved.getFilePath());
        assertEquals(1, sentNotifications.get());

        Report r2 = reportRepository.save(Report.draft(3L, "/tmp/ec3102.pdf", "ec3102.pdf"));
        approvalService.submitForApproval(r2.getId(), admin);
        Report rejected = approvalService.rejectReport(r2.getId(), dean, "Clarify chart labels");
        assertEquals(ReportStatus.REJECTED, rejected.getStatus());
        assertEquals("Clarify chart labels", rejected.getReviewComment());
        assertFalse(auditLogRepository.findByReportId(r1.getId()).isEmpty());
    }

    @Test
    void rejectedReportCanBeRegeneratedAndEmailFailureDoesNotUndoApproval() throws Exception {
        User admin = authService.authenticate("admin", "Admin@2026");
        User dean = authService.authenticate("dean", "Dean@2026");
        Report draft = reportRepository.save(Report.draft(1L, "old.pdf", "old.pdf"));
        approvalService.submitForApproval(draft.getId(), admin);
        approvalService.rejectReport(draft.getId(), dean, "Revise report");
        Report pending = approvalService.resubmitRejectedReport(draft.getId(), admin);
        Path pendingPdf = Path.of(pending.getFilePath());
        byte[] originalContents = Files.readAllBytes(pendingPdf);
        assertEquals(ReportStatus.PENDING_APPROVAL, pending.getStatus());
        assertNull(pending.getReviewComment());
        assertNotEquals("old.pdf", pending.getFileName());
        assertEquals(0, sentNotifications.get());
        failDelivery = true;
        assertThrows(com.sliit.companyg.feedback.domain.exception.EmailDeliveryException.class,
                () -> approvalService.approveReport(draft.getId(), dean, "Reviewed"));
        Report persisted = reportRepository.findById(draft.getId()).orElseThrow();
        assertEquals(ReportStatus.APPROVED, persisted.getStatus());
        assertEquals(DeliveryStatus.FAILED, persisted.getDeliveryStatus());
        assertEquals("Reviewed", persisted.getReviewComment());
        assertEquals(dean.getFullName(), persisted.getReviewerName());
        assertNotEquals(pending.getFilePath(), persisted.getFilePath());
        assertArrayEquals(originalContents, Files.readAllBytes(pendingPdf));
        assertTrue(Files.isRegularFile(Path.of(persisted.getFilePath())));
        assertTrue(auditLogRepository.findByReportId(draft.getId()).stream()
                .anyMatch(entry -> entry.getAction().equals("REPORT_REJECTED")
                        && entry.getDetails().contains("Revise report")));
    }
    @Test
    void adminQueueShowsOnlyRejectedReportsAndGuardsResubmission() {
        User admin = authService.authenticate("admin", "Admin@2026");
        User dean = authService.authenticate("dean", "Dean@2026");
        Report draft = reportRepository.save(Report.draft(1L, "initial.pdf", "initial.pdf"));
        assertThrows(ReportNotApprovedException.class,
                () -> approvalService.resubmitRejectedReport(draft.getId(), admin));
        approvalService.submitForApproval(draft.getId(), admin);
        approvalService.rejectReport(draft.getId(), dean, "Please review the chart");
        assertEquals("Please review the chart", approvalService.getRejectedReports(admin).get(0).getReviewComment());
        assertThrows(SecurityException.class, () -> approvalService.getRejectedReports(dean));
        assertThrows(SecurityException.class, () -> approvalService.resubmitRejectedReport(draft.getId(), dean));
        approvalService.resubmitRejectedReport(draft.getId(), admin);
        assertTrue(approvalService.getRejectedReports(admin).isEmpty());
        assertEquals(0, sentNotifications.get());
    }

    @Test
    void aFailedAuditWriteKeepsThePendingPdfAndRollsBackTheNewRevision() throws Exception {
        User admin = authService.authenticate("admin", "Admin@2026");
        User dean = authService.authenticate("dean", "Dean@2026");
        Report draft = reportRepository.save(Report.draft(1L, "initial.pdf", "initial.pdf"));
        approvalService.submitForApproval(draft.getId(), admin);
        approvalService.rejectReport(draft.getId(), dean, "Revise");
        Report pending = approvalService.resubmitRejectedReport(draft.getId(), admin);
        Path pendingPdf = Path.of(pending.getFilePath());

        jdbc.execute("""
                CREATE TRIGGER fail_test_approval_audit BEFORE INSERT ON audit_logs
                WHEN NEW.action = 'REPORT_APPROVED'
                BEGIN SELECT RAISE(ABORT, 'Simulated audit failure'); END
                """);
        assertThrows(org.springframework.dao.DataAccessException.class,
                () -> approvalService.approveReport(draft.getId(), dean, "Reviewed"));
        Report stored = reportRepository.findById(draft.getId()).orElseThrow();
        assertEquals(ReportStatus.PENDING_APPROVAL, stored.getStatus());
        assertEquals(pendingPdf, Path.of(stored.getFilePath()));
        try (var files = Files.list(pendingPdf.getParent())) {
            assertEquals(java.util.List.of(pendingPdf), files.toList());
        }
        assertEquals(0, sentNotifications.get());
    }

}
