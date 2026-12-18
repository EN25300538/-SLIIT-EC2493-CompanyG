package com.sliit.companyg.feedback.reporting;

import com.sliit.companyg.feedback.analysis.CommentAnalyzer;
import com.sliit.companyg.feedback.analysis.ScoreService;
import com.sliit.companyg.feedback.analysis.SessionAnalysisSummary;
import com.sliit.companyg.feedback.analysis.StatisticsCalculator;
import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.repository.JdbcQuestionRepository;
import com.sliit.companyg.feedback.repository.JdbcResponseRepository;
import com.sliit.companyg.feedback.repository.JdbcSessionRepository;
import com.sliit.companyg.feedback.repository.QuestionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ReportingLayerTest {

    @Test
    void generatesRealPdfReportFromSeededSessionAndSavesWithCanonicalFilename(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("reporting-test.db");
        Path reportsDir = tempDir.resolve("reports");

        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.enforceForeignKeys(true);
        SQLiteDataSource ds = new SQLiteDataSource(sqliteConfig);
        ds.setUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());
        AppConfig.initializeWithSeedData(ds);

        Properties props = new Properties();
        props.setProperty("feedback.db.path", dbFile.toString());
        props.setProperty("feedback.reports.dir", reportsDir.toString());
        props.setProperty("feedback.analysis.min-responses", "5");
        AppConfig appConfig = AppConfig.fromProperties(props);

        JdbcTemplate jdbc = new JdbcTemplate(ds);
        QuestionRepository questionRepo = new JdbcQuestionRepository(jdbc);
        JdbcSessionRepository sessionRepo = new JdbcSessionRepository(jdbc, questionRepo);
        JdbcResponseRepository responseRepo = new JdbcResponseRepository(jdbc);

        ScoreService scoreService = new ScoreService(
                sessionRepo, responseRepo, appConfig, new StatisticsCalculator(), new CommentAnalyzer());
        SessionAnalysisSummary summary = scoreService.analyzeSession(1L);

        PdfReportGenerator generator = new PdfReportGenerator(new ChartGenerator(), appConfig);
        Report report = Report.draft(1L, null, null);
        byte[] pdfBytes = generator.generateReport(summary, report);

        assertTrue(pdfBytes.length > 1000);
        String header = new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII);
        assertEquals("%PDF", header);

        ReportFileStorage storage = new ReportFileStorage(appConfig);
        Path savedPath = storage.saveReport(summary.getSession(), report, pdfBytes);
        assertTrue(Files.exists(savedPath));
        assertEquals("EC2493_L2_Dr_Nimali_Perera_2026-S2_Report.pdf", report.getFileName());
        assertEquals(savedPath.toAbsolutePath().toString(), report.getFilePath());
    }
}
