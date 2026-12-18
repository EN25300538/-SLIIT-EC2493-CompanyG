package com.sliit.companyg.feedback.reporting;

import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Persists generated PDF reports under {@link AppConfig#getReportsDir()} with
 * identifiable filenames containing module code, academic level, LIC name, and semester.
 */
@Component
public class ReportFileStorage {

    private final AppConfig appConfig;

    public ReportFileStorage(AppConfig appConfig) {
        this.appConfig = Objects.requireNonNull(appConfig, "appConfig must not be null");
    }

    /**
     * Builds a filesystem-safe PDF filename including module, level, LIC, and semester.
     */
    public String buildReportFileName(FeedbackSession session) {
        Objects.requireNonNull(session, "session must not be null");
        String module = sanitize(session.getModule().getCode());
        String level = "L" + session.getModule().getLevel();
        String lic = sanitize(session.getLecturer().getFullName());
        String semester = sanitize(session.getSemester().getCode());
        return module + "_" + level + "_" + lic + "_" + semester + "_Report.pdf";
    }

    /**
     * Writes {@code pdfBytes} to {@link AppConfig#getReportsDir()} and updates
     * {@code report.setFileName} and {@code report.setFilePath}.
     */
    public Path saveReport(FeedbackSession session, Report report, byte[] pdfBytes) {
        Objects.requireNonNull(session, "session must not be null");
        Objects.requireNonNull(report, "report must not be null");
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new ReportGenerationException("Cannot save empty PDF report");
        }

        try {
            Path dir = Path.of(appConfig.getReportsDir());
            Files.createDirectories(dir);

            String fileName = buildReportFileName(session);
            Path target = dir.resolve(fileName);
            Files.write(target, pdfBytes);

            report.setFileName(fileName);
            report.setFilePath(target.toAbsolutePath().toString());
            return target;
        } catch (IOException e) {
            throw new ReportGenerationException("Failed to save PDF report to storage", e);
        }
    }

    private String sanitize(String raw) {
        return raw.trim().replaceAll("[^A-Za-z0-9-]+", "_").replaceAll("^_+|_+$", "");
    }
}
