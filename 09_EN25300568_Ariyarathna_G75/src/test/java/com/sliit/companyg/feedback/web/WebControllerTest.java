package com.sliit.companyg.feedback.web;

import com.sliit.companyg.feedback.approval.ReportRepository;
import com.sliit.companyg.feedback.approval.ReportStatus;
import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.notification.NotificationService;
import com.sliit.companyg.feedback.repository.ResponseRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.sql.DataSource;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class WebControllerTest {

    @TempDir
    static Path tempDir;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ResponseRepository responseRepository;

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private NotificationService notificationService;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("feedback.db.path", () -> tempDir.resolve("web-test.db").toString());
        registry.add("feedback.reports.dir", () -> tempDir.resolve("reports").toString());
    }

    @BeforeAll
    static void seedDatabase(@Autowired DataSource dataSource) {
        AppConfig.initializeWithSeedData(dataSource);
    }

    @Test
    void loginControllerAuthenticatesRolesAndRedirects() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));

        mockMvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "WrongPassword"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(model().attributeExists("error"));

        MvcResult adminLogin = mockMvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "Admin@2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel"))
                .andReturn();
        assertNotNull(adminLogin.getRequest().getSession(false));

        MvcResult licLogin = mockMvc.perform(post("/login")
                        .param("username", "nimali")
                        .param("password", "Lic@2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/lic/reports"))
                .andReturn();

        MockHttpSession licSession = (MockHttpSession) licLogin.getRequest().getSession(false);
        mockMvc.perform(get("/lic/reports").session(licSession))
                .andExpect(status().isOk())
                .andExpect(view().name("licReports"));

        mockMvc.perform(get("/logout").session(licSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void studentFlowValidatesCodeRendersDynamicFormAndSubmitsAnonymously() throws Exception {
        mockMvc.perform(get("/student/session/QR-EC2450-2026S2-END"))
                .andExpect(status().isOk())
                .andExpect(view().name("studentCode"));

        // Invalid code
        mockMvc.perform(post("/student/code").param("accessCode", "INVALID-999"))
                .andExpect(status().isOk())
                .andExpect(view().name("studentCode"))
                .andExpect(model().attributeExists("error"));

        // Already used code
        mockMvc.perform(post("/student/code").param("accessCode", "EC2493-A101"))
                .andExpect(status().isOk())
                .andExpect(view().name("studentCode"))
                .andExpect(model().attributeExists("error"));

        // Valid unused code for Session 2 (OPEN)
        mockMvc.perform(post("/student/code").param("accessCode", "EC2450-B201"))
                .andExpect(status().isOk())
                .andExpect(view().name("feedbackForm"))
                .andExpect(model().attributeExists("feedbackSession"))
                .andExpect(model().attribute("accessCode", "EC2450-B201"));

        // Submit anonymous feedback
        int beforeCount = responseRepository.countBySessionId(2L);
        mockMvc.perform(post("/student/submit")
                        .param("sessionId", "2")
                        .param("accessCode", "EC2450-B201")
                        .param("q_1", "5")
                        .param("q_2", "4")
                        .param("q_3", "Appropriate")
                        .param("q_4", "5")
                        .param("q_5", "5")
                        .param("q_6", "Lab Sessions")
                        .param("q_7", "4")
                        .param("q_8", "4")
                        .param("q_9", "5")
                        .param("q_10", "Very helpful labs"))
                .andExpect(status().isOk())
                .andExpect(view().name("confirmation"))
                .andExpect(model().attributeExists("confirmation"))
                .andExpect(content().string(not(containsString("EC2450-B201"))));

        assertEquals(beforeCount + 1, responseRepository.countBySessionId(2L));

        // Replay must be rejected
        mockMvc.perform(post("/student/code").param("accessCode", "EC2450-B201"))
                .andExpect(status().isOk())
                .andExpect(view().name("studentCode"))
                .andExpect(model().attributeExists("error"));
    }

    @Test
    void adminAndDeanWorkflowGeneratesAndApprovesReport() throws Exception {
        // Unauthenticated redirect
        mockMvc.perform(get("/admin/panel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        MockHttpSession adminSession = (MockHttpSession) mockMvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "Admin@2026"))
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(get("/admin/panel").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(view().name("adminPanel"));

        mockMvc.perform(post("/admin/modules").session(adminSession)
                        .param("code", "EC3201")
                        .param("name", "Control Systems")
                        .param("level", "3")
                        .param("department", "EEE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel"));

        mockMvc.perform(get("/admin/qr").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(view().name("qrCodeGenerator"));

        mockMvc.perform(post("/admin/qr/generate").session(adminSession)
                        .param("sessionId", "2")
                        .param("count", "3"))
                .andExpect(status().isOk())
                .andExpect(view().name("qrCodeGenerator"))
                .andExpect(model().attributeExists("generatedCodes"));

        // Close session 1 and generate report (35 responses -> PENDING_APPROVAL)
        mockMvc.perform(post("/admin/sessions/1/close").session(adminSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel"));

        Long pendingReportId = reportRepository.findByStatus(ReportStatus.PENDING_APPROVAL)
                .stream().findFirst().orElseThrow().getId();

        // Dean logs in and approves the report
        MockHttpSession deanSession = (MockHttpSession) mockMvc.perform(post("/login")
                        .param("username", "dean")
                        .param("password", "Dean@2026"))
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(get("/dean/review").session(deanSession))
                .andExpect(status().isOk())
                .andExpect(view().name("deanReview"));

        mockMvc.perform(post("/dean/review").session(deanSession)
                        .param("approve", pendingReportId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dean/review"));

        assertEquals(ReportStatus.APPROVED, reportRepository.findById(pendingReportId).orElseThrow().getStatus());

        // Delete Session 3 (which has responses and access codes) as Admin
        mockMvc.perform(post("/admin/sessions/3/delete").session(adminSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel"));
        assertEquals(0, responseRepository.countBySessionId(3L));
    }

    @Test
    void adminCanDeleteUnreferencedRecordsAndIsWarnedForReferencedRecords() throws Exception {
        MockHttpSession adminSession = (MockHttpSession) mockMvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "Admin@2026"))
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(post("/admin/modules/1/delete").session(adminSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel"))
                .andExpect(flash().attributeExists("error"));
        mockMvc.perform(post("/admin/lecturers/1/delete").session(adminSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel"))
                .andExpect(flash().attributeExists("error"));

        jdbcTemplate.update(
                "INSERT INTO modules (code, name, level, department, active) VALUES (?, ?, ?, ?, ?)",
                "EC4998", "Temporary Module", 4, "EEE", 1);
        Long moduleId = jdbcTemplate.queryForObject(
                "SELECT id FROM modules WHERE code = ?", Long.class, "EC4998");
        mockMvc.perform(post("/admin/modules/{id}/delete", moduleId).session(adminSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel"))
                .andExpect(flash().attributeExists("message"));

        jdbcTemplate.update(
                "INSERT INTO lecturers (staff_id, full_name, email, department, active) VALUES (?, ?, ?, ?, ?)",
                "SLIIT-LIC-998", "Temporary Lecturer", "temporary.lecturer@sliit.example.lk", "EEE", 1);
        Long lecturerId = jdbcTemplate.queryForObject(
                "SELECT id FROM lecturers WHERE staff_id = ?", Long.class, "SLIIT-LIC-998");
        mockMvc.perform(post("/admin/lecturers/{id}/delete", lecturerId).session(adminSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel"))
                .andExpect(flash().attributeExists("message"));
    }
}
