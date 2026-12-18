package com.sliit.companyg.feedback.notification;

import com.sliit.companyg.feedback.approval.DeliveryStatus;
import com.sliit.companyg.feedback.approval.JdbcReportRepository;
import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.approval.ReportRepository;
import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.exception.EmailDeliveryException;
import com.sliit.companyg.feedback.domain.exception.ReportNotApprovedException;
import com.sliit.companyg.feedback.repository.JdbcQuestionRepository;
import com.sliit.companyg.feedback.repository.JdbcSessionRepository;
import com.sliit.companyg.feedback.security.AuditLogRepository;
import com.sliit.companyg.feedback.security.JdbcAuditLogRepository;
import com.sliit.companyg.feedback.security.JdbcUserRepository;
import jakarta.mail.MessagingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EmailServiceTest {

    private AppConfig appConfig;
    private JdbcSessionRepository sessionRepository;
    private ReportRepository reportRepository;
    private JdbcUserRepository userRepository;
    private AuditLogRepository auditLogRepository;
    private Path dummyPdf;

    @BeforeEach
    void setUp(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("email-test.db");
        dummyPdf = tempDir.resolve("EC2493_Report.pdf");
        Files.writeString(dummyPdf, "%PDF-1.4 test");

        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.enforceForeignKeys(true);
        SQLiteDataSource ds = new SQLiteDataSource(sqliteConfig);
        ds.setUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());
        AppConfig.initializeWithSeedData(ds);

        Properties props = new Properties();
        props.setProperty("feedback.db.path", dbFile.toString());
        props.setProperty("feedback.smtp.max-retries", "2");
        appConfig = AppConfig.fromProperties(props);

        JdbcTemplate jdbc = new JdbcTemplate(ds);
        sessionRepository = new JdbcSessionRepository(jdbc, new JdbcQuestionRepository(jdbc));
        reportRepository = new JdbcReportRepository(jdbc);
        userRepository = new JdbcUserRepository(jdbc);
        auditLogRepository = new JdbcAuditLogRepository(jdbc);
    }

    @Test
    void rejectsSendingUnapprovedReport() {
        EmailService service = new EmailService(
                appConfig, sessionRepository, reportRepository, userRepository, auditLogRepository, msg -> {});
        Report draft = reportRepository.save(Report.draft(1L, dummyPdf.toString(), "EC2493_Report.pdf"));

        assertThrows(ReportNotApprovedException.class, () -> service.sendApprovedReport(draft));
        draft.submitForApproval();
        assertThrows(ReportNotApprovedException.class, () -> service.sendApprovedReport(draft));
    }

    @Test
    void sendsApprovedReportAndTracksSentStatus() {
        AtomicInteger sends = new AtomicInteger(0);
        EmailService service = new EmailService(
                appConfig, sessionRepository, reportRepository, userRepository, auditLogRepository,
                msg -> sends.incrementAndGet());

        Report report = reportRepository.save(Report.draft(1L, dummyPdf.toString(), "EC2493_Report.pdf"));
        report.submitForApproval();
        report.approve(2L, "Approved");
        reportRepository.save(report);

        service.sendApprovedReport(report);
        assertEquals(1, sends.get());
        assertEquals(DeliveryStatus.SENT, report.getDeliveryStatus());
        assertEquals(1, report.getDeliveryAttempts());
    }

    @Test
    void retriesAndThrowsEmailDeliveryExceptionOnExhaustion() {
        AtomicInteger attempts = new AtomicInteger(0);
        EmailService service = new EmailService(
                appConfig, sessionRepository, reportRepository, userRepository, auditLogRepository,
                msg -> {
                    attempts.incrementAndGet();
                    throw new MessagingException("SMTP connection refused");
                });

        Report report = reportRepository.save(Report.draft(1L, dummyPdf.toString(), "EC2493_Report.pdf"));
        report.submitForApproval();
        report.approve(2L, "Approved");
        reportRepository.save(report);

        assertThrows(EmailDeliveryException.class, () -> service.sendApprovedReport(report));
        // 3 report attempts (1 + 2 retries) + 1 admin alert attempt
        assertEquals(4, attempts.get());
        assertEquals(DeliveryStatus.FAILED, report.getDeliveryStatus());
        assertEquals(3, report.getDeliveryAttempts());
    }
}
