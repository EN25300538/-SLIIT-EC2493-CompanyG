package com.sliit.companyg.feedback.security;

import com.sliit.companyg.feedback.config.AppConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SecurityAndAuthTest {

    private PasswordHasher passwordHasher;
    private UserRepository userRepository;
    private AuditLogRepository auditLogRepository;
    private AuthService authService;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        Path dbFile = tempDir.resolve("security-test.db");
        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.enforceForeignKeys(true);
        SQLiteDataSource ds = new SQLiteDataSource(sqliteConfig);
        ds.setUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());
        AppConfig.initializeWithSeedData(ds);

        JdbcTemplate jdbc = new JdbcTemplate(ds);
        passwordHasher = new PasswordHasher();
        userRepository = new JdbcUserRepository(jdbc);
        auditLogRepository = new JdbcAuditLogRepository(jdbc);
        authService = new AuthService(userRepository, passwordHasher, auditLogRepository);
    }

    @Test
    void passwordHasherGeneratesUniqueSaltsAndVerifiesWithoutPlaintext() {
        String salt1 = passwordHasher.generateSalt();
        String salt2 = passwordHasher.generateSalt();
        assertNotEquals(salt1, salt2);

        String hash = passwordHasher.hash("Sliit@2026!", salt1);
        assertNotEquals("Sliit@2026!", hash);
        assertTrue(passwordHasher.verify("Sliit@2026!", salt1, hash));
        assertFalse(passwordHasher.verify("WrongPass", salt1, hash));
    }

    @Test
    void authenticatesStaffRolesEnforcesRbacAndLogsAuditEntries() {
        // Verify seeded accounts from seed.sql authenticate cleanly
        User seededAdmin = authService.authenticate("admin", "Admin@2026");
        assertEquals(UserRole.ADMIN, seededAdmin.getRole());
        User seededDean = authService.authenticate("dean", "Dean@2026");
        assertEquals(UserRole.DEAN, seededDean.getRole());
        User seededLic = authService.authenticate("nimali", "Lic@2026");
        assertEquals(UserRole.LIC, seededLic.getRole());

        String adminSalt = passwordHasher.generateSalt();
        Administrator admin = new Administrator(
                null, "admin1", passwordHasher.hash("AdminPass1", adminSalt),
                adminSalt, "Faculty Admin", "admin1@sliit.lk", true);
        userRepository.save(admin);

        String deanSalt = passwordHasher.generateSalt();
        Dean dean = new Dean(
                null, "dean1", passwordHasher.hash("DeanPass1", deanSalt),
                deanSalt, "Prof. Dean", "dean1@sliit.lk", true);
        userRepository.save(dean);

        String licSalt = passwordHasher.generateSalt();
        LecturerInCharge lic = new LecturerInCharge(
                null, "lic_test", passwordHasher.hash("LicPass1", licSalt),
                licSalt, "Dr. Test LIC", "lic_test@sliit.lk", 1L, true);
        userRepository.save(lic);

        User loggedInAdmin = authService.authenticate("admin1", "AdminPass1");
        assertEquals(UserRole.ADMIN, loggedInAdmin.getRole());
        assertTrue(loggedInAdmin.canManageFeedbackSetup());
        assertFalse(loggedInAdmin.canApproveReports());

        User loggedInDean = authService.authenticate("dean1", "DeanPass1");
        assertEquals(UserRole.DEAN, loggedInDean.getRole());
        assertTrue(loggedInDean.canApproveReports());

        User loggedInLic = authService.authenticate("lic_test", "LicPass1");
        assertEquals(UserRole.LIC, loggedInLic.getRole());
        assertTrue(loggedInLic.canViewLecturerReport(1L));
        assertFalse(loggedInLic.canViewLecturerReport(2L));

        assertThrows(SecurityException.class, () -> authService.authenticate("admin1", "bad-pass"));
        assertThrows(SecurityException.class, () -> authService.requireRole(loggedInLic, UserRole.ADMIN, UserRole.DEAN));
        assertThrows(SecurityException.class, () -> authService.requireCanViewLecturerReport(loggedInLic, 2L));

        List<AuditLog> logs = auditLogRepository.findAll();
        assertEquals(6, logs.size());
    }
}
