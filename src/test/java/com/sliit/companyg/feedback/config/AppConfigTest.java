package com.sliit.companyg.feedback.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class AppConfigTest {

    @Test
    void loadsApplicationPropertiesFromClasspath() throws IOException {
        AppConfig config = AppConfig.loadFromClasspath("application.properties");
        assertEquals("data/feedback.db", config.getDbPath());
        assertEquals("jdbc:sqlite:data/feedback.db", config.getJdbcUrl());
        assertEquals(5, config.getMinimumResponseThreshold());
        assertEquals("data/reports", config.getReportsDir());
        assertEquals("localhost", config.getSmtpHost());
        assertEquals(1025, config.getSmtpPort());
        assertEquals("noreply-feedback@sliit.lk", config.getSmtpFrom());
        assertEquals(3, config.getSmtpMaxRetries());
    }

    @Test
    void loadsExternalConfigurationFile(@TempDir Path tempDir) throws IOException {
        Path cfg = tempDir.resolve("custom.properties");
        Files.writeString(cfg, """
                feedback.db.path=custom/test.db
                feedback.analysis.min-responses=10
                feedback.reports.dir=custom/reports
                feedback.smtp.host=sandbox.smtp.mailtrap.io
                feedback.smtp.port=2525
                feedback.smtp.username=user123
                feedback.smtp.password=pass123
                feedback.smtp.from=dean@sliit.lk
                feedback.smtp.auth=true
                feedback.smtp.starttls=true
                feedback.smtp.max-retries=5
                """);

        AppConfig config = AppConfig.load(cfg);
        assertEquals("custom/test.db", config.getDbPath());
        assertEquals(10, config.getMinimumResponseThreshold());
        assertEquals("custom/reports", config.getReportsDir());
        assertEquals("sandbox.smtp.mailtrap.io", config.getSmtpHost());
        assertEquals(2525, config.getSmtpPort());
        assertEquals("user123", config.getSmtpUsername());
        assertTrue(config.isSmtpAuth());
        assertTrue(config.isSmtpStartTls());
        assertEquals(5, config.getSmtpMaxRetries());
    }

    @Test
    void rejectsInvalidConfigValues() {
        Properties props = new Properties();
        props.setProperty("feedback.analysis.min-responses", "0");
        assertThrows(IllegalArgumentException.class, () -> AppConfig.fromProperties(props));

        props.setProperty("feedback.analysis.min-responses", "5");
        props.setProperty("feedback.smtp.port", "70000");
        assertThrows(IllegalArgumentException.class, () -> AppConfig.fromProperties(props));

        assertThrows(IOException.class, () -> AppConfig.loadFromClasspath("does-not-exist.properties"));
    }
}
