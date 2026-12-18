package com.sliit.companyg.feedback.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

/**
 * Central configuration loader for database path, SMTP settings, report directory,
 * and the minimum-response anonymity threshold.
 * Supports both Spring {@link Environment} injection and standalone {@link Properties}
 * or file-based loading for CLI/unit testing.
 */
@Configuration
public class AppConfig {

    public static final String DEFAULT_DB_PATH = "data/feedback.db";
    public static final int DEFAULT_MIN_RESPONSES = 5;
    public static final String DEFAULT_REPORTS_DIR = "data/reports";
    public static final String DEFAULT_SMTP_HOST = "localhost";
    public static final int DEFAULT_SMTP_PORT = 1025;
    public static final String DEFAULT_SMTP_FROM = "noreply-feedback@sliit.lk";
    public static final int DEFAULT_SMTP_MAX_RETRIES = 3;

    private final String dbPath;
    private final int minimumResponseThreshold;
    private final String reportsDir;
    private final String smtpHost;
    private final int smtpPort;
    private final String smtpUsername;
    private final String smtpPassword;
    private final String smtpFrom;
    private final boolean smtpAuth;
    private final boolean smtpStartTls;
    private final int smtpMaxRetries;

    /**
     * Spring-managed constructor reading properties from {@link Environment}.
     *
     * @param env Spring environment bound to {@code application.properties}
     */
    @Autowired
    public AppConfig(Environment env) {
        this(
                env.getProperty("feedback.db.path", DEFAULT_DB_PATH),
                Integer.parseInt(env.getProperty("feedback.analysis.min-responses", String.valueOf(DEFAULT_MIN_RESPONSES))),
                env.getProperty("feedback.reports.dir", DEFAULT_REPORTS_DIR),
                env.getProperty("feedback.smtp.host", DEFAULT_SMTP_HOST),
                Integer.parseInt(env.getProperty("feedback.smtp.port", String.valueOf(DEFAULT_SMTP_PORT))),
                env.getProperty("feedback.smtp.username", ""),
                env.getProperty("feedback.smtp.password", ""),
                env.getProperty("feedback.smtp.from", DEFAULT_SMTP_FROM),
                Boolean.parseBoolean(env.getProperty("feedback.smtp.auth", "false")),
                Boolean.parseBoolean(env.getProperty("feedback.smtp.starttls", "false")),
                Integer.parseInt(env.getProperty("feedback.smtp.max-retries", String.valueOf(DEFAULT_SMTP_MAX_RETRIES)))
        );
    }

    /**
     * Constructs an {@code AppConfig} with explicit validated settings.
     */
    public AppConfig(
            String dbPath,
            int minimumResponseThreshold,
            String reportsDir,
            String smtpHost,
            int smtpPort,
            String smtpUsername,
            String smtpPassword,
            String smtpFrom,
            boolean smtpAuth,
            boolean smtpStartTls,
            int smtpMaxRetries) {
        if (dbPath == null || dbPath.isBlank()) {
            throw new IllegalArgumentException("feedback.db.path must not be blank");
        }
        if (minimumResponseThreshold < 1) {
            throw new IllegalArgumentException("feedback.analysis.min-responses must be >= 1");
        }
        if (reportsDir == null || reportsDir.isBlank()) {
            throw new IllegalArgumentException("feedback.reports.dir must not be blank");
        }
        if (smtpHost == null || smtpHost.isBlank()) {
            throw new IllegalArgumentException("feedback.smtp.host must not be blank");
        }
        if (smtpPort < 1 || smtpPort > 65535) {
            throw new IllegalArgumentException("feedback.smtp.port must be between 1 and 65535");
        }
        if (smtpFrom == null || smtpFrom.isBlank()) {
            throw new IllegalArgumentException("feedback.smtp.from must not be blank");
        }
        if (smtpMaxRetries < 0) {
            throw new IllegalArgumentException("feedback.smtp.max-retries must be >= 0");
        }

        this.dbPath = dbPath.trim();
        this.minimumResponseThreshold = minimumResponseThreshold;
        this.reportsDir = reportsDir.trim();
        this.smtpHost = smtpHost.trim();
        this.smtpPort = smtpPort;
        this.smtpUsername = smtpUsername == null ? "" : smtpUsername;
        this.smtpPassword = smtpPassword == null ? "" : smtpPassword;
        this.smtpFrom = smtpFrom.trim();
        this.smtpAuth = smtpAuth;
        this.smtpStartTls = smtpStartTls;
        this.smtpMaxRetries = smtpMaxRetries;
    }

    /**
     * Loads configuration from an external {@code .properties} file.
     *
     * @param propertiesPath path to the properties file
     * @return validated {@link AppConfig}
     * @throws IOException if the file cannot be read
     */
    public static AppConfig load(Path propertiesPath) throws IOException {
        Objects.requireNonNull(propertiesPath, "propertiesPath must not be null");
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(propertiesPath)) {
            props.load(in);
        }
        return fromProperties(props);
    }

    /**
     * Loads configuration from a classpath resource such as {@code application.properties}.
     *
     * @param resourceName classpath resource path
     * @return validated {@link AppConfig}
     * @throws IOException if the resource cannot be found or read
     */
    public static AppConfig loadFromClasspath(String resourceName) throws IOException {
        Objects.requireNonNull(resourceName, "resourceName must not be null");
        Properties props = new Properties();
        try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (in == null) {
                throw new IOException("Configuration resource not found on classpath: " + resourceName);
            }
            props.load(in);
        }
        return fromProperties(props);
    }

    /**
     * Parses an {@link AppConfig} from a {@link Properties} instance.
     *
     * @param props key-value configuration properties
     * @return validated {@link AppConfig}
     */
    public static AppConfig fromProperties(Properties props) {
        Objects.requireNonNull(props, "props must not be null");
        return new AppConfig(
                resolvePlaceholder(props.getProperty("feedback.db.path"), DEFAULT_DB_PATH),
                parseInt(props.getProperty("feedback.analysis.min-responses"), DEFAULT_MIN_RESPONSES),
                resolvePlaceholder(props.getProperty("feedback.reports.dir"), DEFAULT_REPORTS_DIR),
                resolvePlaceholder(props.getProperty("feedback.smtp.host"), DEFAULT_SMTP_HOST),
                parseInt(props.getProperty("feedback.smtp.port"), DEFAULT_SMTP_PORT),
                resolvePlaceholder(props.getProperty("feedback.smtp.username"), ""),
                resolvePlaceholder(props.getProperty("feedback.smtp.password"), ""),
                resolvePlaceholder(props.getProperty("feedback.smtp.from"), DEFAULT_SMTP_FROM),
                Boolean.parseBoolean(resolvePlaceholder(props.getProperty("feedback.smtp.auth"), "false")),
                Boolean.parseBoolean(resolvePlaceholder(props.getProperty("feedback.smtp.starttls"), "false")),
                parseInt(props.getProperty("feedback.smtp.max-retries"), DEFAULT_SMTP_MAX_RETRIES)
        );
    }

    private static String resolvePlaceholder(String raw, String fallback) {
        if (raw == null) {
            return fallback;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("${") && trimmed.endsWith("}")) {
            int colonIdx = trimmed.indexOf(':');
            if (colonIdx >= 0) {
                return trimmed.substring(colonIdx + 1, trimmed.length() - 1);
            }
            return fallback;
        }
        return trimmed.isEmpty() ? fallback : trimmed;
    }

    private static int parseInt(String raw, int fallback) {
        String resolved = resolvePlaceholder(raw, "");
        if (resolved.isBlank()) {
            return fallback;
        }
        return Integer.parseInt(resolved);
    }

    /**
     * Creates a SQLite {@link DataSource} with foreign keys enforced on every connection
     * and ensures the schema is initialized.
     *
     * @return configured SQLite {@link DataSource}
     */
    @Bean
    public DataSource dataSource() {
        ensureDbParentDirectoryExists();
        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.enforceForeignKeys(true);
        sqliteConfig.setBusyTimeout(5000);

        SQLiteDataSource dataSource = new SQLiteDataSource(sqliteConfig);
        dataSource.setUrl(getJdbcUrl());

        initializeSchema(dataSource);
        return dataSource;
    }

    /**
     * Executes {@code schema.sql} against the provided {@link DataSource}.
     *
     * @param dataSource target SQLite data source
     */
    public static void initializeSchema(DataSource dataSource) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource("schema.sql"));
        populator.execute(dataSource);
    }

    /**
     * Executes both {@code schema.sql} and {@code seed.sql} against the provided {@link DataSource}.
     *
     * @param dataSource target SQLite data source
     */
    public static void initializeWithSeedData(DataSource dataSource) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource("schema.sql"));
        populator.addScript(new ClassPathResource("seed.sql"));
        populator.execute(dataSource);
    }

    private void ensureDbParentDirectoryExists() {
        if (dbPath.startsWith(":memory:") || dbPath.startsWith("file:")) {
            return;
        }
        Path parent = Path.of(dbPath).getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to create database directory: " + parent, e);
            }
        }
    }

    public String getDbPath() {
        return dbPath;
    }

    public String getJdbcUrl() {
        return "jdbc:sqlite:" + dbPath;
    }

    public int getMinimumResponseThreshold() {
        return minimumResponseThreshold;
    }

    public String getReportsDir() {
        return reportsDir;
    }

    public String getSmtpHost() {
        return smtpHost;
    }

    public int getSmtpPort() {
        return smtpPort;
    }

    public String getSmtpUsername() {
        return smtpUsername;
    }

    public String getSmtpPassword() {
        return smtpPassword;
    }

    public String getSmtpFrom() {
        return smtpFrom;
    }

    public boolean isSmtpAuth() {
        return smtpAuth;
    }

    public boolean isSmtpStartTls() {
        return smtpStartTls;
    }

    public int getSmtpMaxRetries() {
        return smtpMaxRetries;
    }
}
