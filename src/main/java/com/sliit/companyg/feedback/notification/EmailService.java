package com.sliit.companyg.feedback.notification;

import com.sliit.companyg.feedback.approval.DeliveryStatus;
import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.approval.ReportRepository;
import com.sliit.companyg.feedback.approval.ReportStatus;
import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.exception.EmailDeliveryException;
import com.sliit.companyg.feedback.domain.exception.ReportNotApprovedException;
import com.sliit.companyg.feedback.repository.SessionRepository;
import com.sliit.companyg.feedback.security.AuditLog;
import com.sliit.companyg.feedback.security.AuditLogRepository;
import com.sliit.companyg.feedback.security.User;
import com.sliit.companyg.feedback.security.UserRepository;
import com.sliit.companyg.feedback.security.UserRole;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.Objects;
import java.util.Properties;

/**
 * Jakarta Mail implementation of {@link NotificationService} with configurable retries
 * and delivery status tracking ({@code SENT}, {@code FAILED}, {@code RETRYING}).
 */
@Service
public class EmailService implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    @FunctionalInterface
    public interface MailTransport {
        void send(MimeMessage message) throws MessagingException;
    }

    private final AppConfig appConfig;
    private final SessionRepository sessionRepository;
    private final ReportRepository reportRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final MailTransport mailTransport;

    @Autowired
    public EmailService(
            AppConfig appConfig,
            SessionRepository sessionRepository,
            ReportRepository reportRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository) {
        this(appConfig, sessionRepository, reportRepository, userRepository, auditLogRepository, Transport::send);
    }

    public EmailService(
            AppConfig appConfig,
            SessionRepository sessionRepository,
            ReportRepository reportRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            MailTransport mailTransport) {
        this.appConfig = Objects.requireNonNull(appConfig, "appConfig must not be null");
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
        this.reportRepository = Objects.requireNonNull(reportRepository, "reportRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.auditLogRepository = Objects.requireNonNull(auditLogRepository, "auditLogRepository must not be null");
        this.mailTransport = Objects.requireNonNull(mailTransport, "mailTransport must not be null");
    }

    @Override
    public void sendApprovedReport(Report report) {
        Objects.requireNonNull(report, "report must not be null");
        if (report.getStatus() != ReportStatus.APPROVED) {
            throw new ReportNotApprovedException(
                    "Report " + report.getId() + " cannot be emailed in status " + report.getStatus());
        }

        FeedbackSession session = sessionRepository.findById(report.getSessionId())
                .orElseThrow(() -> new IllegalArgumentException("Session not found: " + report.getSessionId()));

        String recipient = session.getLecturer().getEmail();
        int maxAttempts = 1 + appConfig.getSmtpMaxRetries();
        MessagingException lastException = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            report.incrementDeliveryAttempts();
            try {
                MimeMessage message = buildReportMessage(session, report, recipient);
                mailTransport.send(message);

                report.setDeliveryStatus(DeliveryStatus.SENT);
                reportRepository.save(report);
                auditLogRepository.save(AuditLog.of(
                        null, report.getId(), "system", UserRole.ADMIN,
                        "EMAIL_SENT", "Delivered approved report to " + recipient, null));
                return;
            } catch (MessagingException | IOException ex) {
                lastException = ex instanceof MessagingException me ? me : new MessagingException("Attachment error", ex);
                boolean hasMoreAttempts = attempt < maxAttempts;
                report.setDeliveryStatus(hasMoreAttempts ? DeliveryStatus.RETRYING : DeliveryStatus.FAILED);
                reportRepository.save(report);
                log.warn("Email delivery attempt {}/{} failed for report {}: {}",
                        attempt, maxAttempts, report.getId(), ex.getMessage());
            }
        }

        auditLogRepository.save(AuditLog.of(
                null, report.getId(), "system", UserRole.ADMIN,
                "EMAIL_FAILED", "Failed to deliver report to " + recipient + " after " + maxAttempts + " attempts", null));
        alertAdministrator(
                "Report Email Delivery Failed: " + session.getModule().getCode(),
                "Failed to email approved report " + report.getId() + " to " + recipient + " after " + maxAttempts + " attempts.");
        throw new EmailDeliveryException(
                "Failed to deliver report " + report.getId() + " to " + recipient + " after " + maxAttempts + " attempts",
                lastException);
    }

    @Override
    public void alertAdministrator(String subject, String message) {
        log.warn("ADMIN ALERT [{}]: {}", subject, message);
        String adminEmail = userRepository.findAll().stream()
                .filter(u -> u.isActive() && u.getRole() == UserRole.ADMIN)
                .map(User::getEmail)
                .findFirst()
                .orElse(appConfig.getSmtpFrom());

        try {
            MimeMessage mail = new MimeMessage(createMailSession());
            mail.setFrom(new InternetAddress(appConfig.getSmtpFrom()));
            mail.setRecipients(Message.RecipientType.TO, InternetAddress.parse(adminEmail));
            mail.setSubject("[SLIIT Feedback System Alert] " + subject);
            mail.setText(message);
            mailTransport.send(mail);
        } catch (MessagingException ex) {
            log.warn("Could not send admin alert email to {}: {}", adminEmail, ex.getMessage());
        }
    }

    private MimeMessage buildReportMessage(FeedbackSession session, Report report, String recipient)
            throws MessagingException, IOException {
        MimeMessage mail = new MimeMessage(createMailSession());
        mail.setFrom(new InternetAddress(appConfig.getSmtpFrom()));
        mail.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipient));
        mail.setSubject(String.format("Approved Student Feedback Report: %s - %s (%s)",
                session.getModule().getCode(),
                session.getModule().getName(),
                session.getSemester().getCode()));

        MimeBodyPart textPart = new MimeBodyPart();
        textPart.setText(String.format(
                "Dear %s,%n%nPlease find attached the Dean-approved anonymous student feedback report for %s (%s), %s.%n%n"
                        + "Regards,%nSLIIT Faculty of Engineering Feedback System",
                session.getLecturer().getFullName(),
                session.getModule().getCode(),
                session.getModule().getName(),
                session.getSemester().getName()));

        Multipart multipart = new MimeMultipart();
        multipart.addBodyPart(textPart);

        if (report.getFilePath() != null && !report.getFilePath().isBlank()) {
            File pdfFile = new File(report.getFilePath());
            if (pdfFile.exists()) {
                MimeBodyPart attachment = new MimeBodyPart();
                attachment.attachFile(pdfFile);
                multipart.addBodyPart(attachment);
            }
        }

        mail.setContent(multipart);
        return mail;
    }

    private Session createMailSession() {
        Properties props = new Properties();
        props.put("mail.smtp.host", appConfig.getSmtpHost());
        props.put("mail.smtp.port", String.valueOf(appConfig.getSmtpPort()));
        props.put("mail.smtp.auth", String.valueOf(appConfig.isSmtpAuth()));
        props.put("mail.smtp.starttls.enable", String.valueOf(appConfig.isSmtpStartTls()));

        if (appConfig.isSmtpAuth()) {
            return Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(appConfig.getSmtpUsername(), appConfig.getSmtpPassword());
                }
            });
        }
        return Session.getInstance(props);
    }
}
