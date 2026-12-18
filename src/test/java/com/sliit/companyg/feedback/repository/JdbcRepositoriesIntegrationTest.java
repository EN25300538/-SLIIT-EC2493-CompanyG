package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.AccessCode;
import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.MultipleChoiceQuestion;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.QuestionAnalysis;
import com.sliit.companyg.feedback.domain.QuestionType;
import com.sliit.companyg.feedback.domain.RatingQuestion;
import com.sliit.companyg.feedback.domain.Response;
import com.sliit.companyg.feedback.domain.SessionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JdbcRepositoriesIntegrationTest {

    private JdbcTemplate jdbcTemplate;
    private QuestionRepository questionRepository;
    private SessionRepository sessionRepository;
    private ResponseRepository responseRepository;
    private AccessCodeRepository accessCodeRepository;
    private ModuleRepository moduleRepository;
    private LecturerRepository lecturerRepository;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        Path dbFile = tempDir.resolve("test-feedback.db");
        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.enforceForeignKeys(true);

        SQLiteDataSource dataSource = new SQLiteDataSource(sqliteConfig);
        dataSource.setUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());

        AppConfig.initializeWithSeedData(dataSource);
        jdbcTemplate = new JdbcTemplate(dataSource);

        questionRepository = new JdbcQuestionRepository(jdbcTemplate);
        sessionRepository = new JdbcSessionRepository(jdbcTemplate, questionRepository);
        responseRepository = new JdbcResponseRepository(jdbcTemplate);
        accessCodeRepository = new JdbcAccessCodeRepository(jdbcTemplate);
        moduleRepository = new JdbcModuleRepository(jdbcTemplate);
        lecturerRepository = new JdbcLecturerRepository(jdbcTemplate);
    }

    @Test
    void enforcesSection8AnonymitySchemaBetweenAccessCodesAndResponses() {
        List<String> accessCodeColumns = jdbcTemplate.query(
                "PRAGMA table_info(access_codes)",
                (rs, rowNum) -> rs.getString("name"));
        List<String> responseColumns = jdbcTemplate.query(
                "PRAGMA table_info(responses)",
                (rs, rowNum) -> rs.getString("name"));

        assertFalse(accessCodeColumns.contains("response_id"));
        assertFalse(accessCodeColumns.contains("used_at"));
        assertFalse(accessCodeColumns.contains("created_at"));

        assertFalse(responseColumns.contains("access_code"));
        assertFalse(responseColumns.contains("access_code_id"));
        assertFalse(responseColumns.contains("student_id"));
        assertFalse(responseColumns.contains("user_id"));
        assertFalse(responseColumns.contains("ip_address"));
        assertFalse(responseColumns.contains("created_at"));

        // Verify no foreign key connects access_codes and responses
        List<String> responseFkTargets = jdbcTemplate.query(
                "PRAGMA foreign_key_list(responses)",
                (rs, rowNum) -> rs.getString("table"));
        List<String> accessCodeFkTargets = jdbcTemplate.query(
                "PRAGMA foreign_key_list(access_codes)",
                (rs, rowNum) -> rs.getString("table"));

        assertFalse(responseFkTargets.contains("access_codes"));
        assertFalse(accessCodeFkTargets.contains("responses"));
    }

    @Test
    void seedDataPopulates35AnonymousResponsesAndSupportsPolymorphicAnalysis() {
        assertEquals(35, responseRepository.countBySessionId(1L));
        assertEquals(3, responseRepository.countBySessionId(3L));

        FeedbackSession session1 = sessionRepository.findById(1L).orElseThrow();
        assertEquals("EC2493", session1.getModule().getCode());
        assertEquals("Dr. Nimali Perera", session1.getLecturer().getFullName());
        assertEquals("2026-S2", session1.getSemester().getCode());
        assertEquals(11, session1.getQuestions().size());
        assertEquals(SessionStatus.CLOSED, session1.getStatus());

        List<Answer> answers = responseRepository.findAnswersBySessionId(1L);
        assertFalse(answers.isEmpty());

        Question q1 = session1.getQuestions().get(0);
        QuestionAnalysis q1Analysis = q1.analyze(answers);
        assertEquals(35L, q1Analysis.getCount());
        assertTrue(q1Analysis.getMean() > 3.5 && q1Analysis.getMean() <= 5.0);

        Question q3 = session1.getQuestions().get(2);
        assertEquals(QuestionType.MULTIPLE_CHOICE, q3.getQuestionType());
        QuestionAnalysis q3Analysis = q3.analyze(answers);
        assertEquals(35L, q3Analysis.getCount());

        Question q10 = session1.getQuestions().get(9);
        assertEquals(QuestionType.TEXT, q10.getQuestionType());
        QuestionAnalysis q10Analysis = q10.analyze(answers);
        assertTrue(q10Analysis.getComments().size() >= 15);
    }

    @Test
    void crudOperationsWorkAcrossAllFourRepositories() {
        // QuestionRepository CRUD
        RatingQuestion newQ = new RatingQuestion(null, "Labs", "Lab equipment was reliable", true, 12, true);
        Question savedQ = questionRepository.save(newQ);
        assertNotNull(savedQ.getId());

        MultipleChoiceQuestion mcUpdate = new MultipleChoiceQuestion(
                savedQ.getId(), "Labs", "Lab equipment rating?", false, 12, true, List.of("Good", "Fair", "Poor"));
        questionRepository.save(mcUpdate);
        Question reloadedQ = questionRepository.findById(savedQ.getId()).orElseThrow();
        assertEquals(QuestionType.MULTIPLE_CHOICE, reloadedQ.getQuestionType());

        questionRepository.assignToSession(2L, savedQ.getId(), 12);
        assertEquals(12, questionRepository.findBySessionId(2L).size());
        questionRepository.deactivate(savedQ.getId());
        assertFalse(questionRepository.findById(savedQ.getId()).orElseThrow().isActive());

        // SessionRepository CRUD
        FeedbackSession openSession = sessionRepository.findByQrToken("QR-EC2450-2026S2-END").orElseThrow();
        assertEquals(SessionStatus.OPEN, openSession.getStatus());
        FeedbackSession newSession = new FeedbackSession(
                null,
                openSession.getModule(),
                openSession.getLecturer(),
                openSession.getSemester(),
                "EC2450 Mid-Semester Check",
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 10),
                55,
                SessionStatus.SCHEDULED,
                "QR-EC2450-MID",
                List.of(reloadedQ));
        FeedbackSession savedSession = sessionRepository.save(newSession);
        assertNotNull(savedSession.getId());
        sessionRepository.updateStatus(savedSession.getId(), SessionStatus.OPEN);
        assertEquals(SessionStatus.OPEN, sessionRepository.findById(savedSession.getId()).orElseThrow().getStatus());
        assertFalse(sessionRepository.findByStatus(SessionStatus.OPEN).isEmpty());

        // AccessCodeRepository single-use redemption
        AccessCode freshCode = new AccessCode(null, 2L, "EC2450-TEST-999", false);
        accessCodeRepository.saveAll(List.of(freshCode));
        Optional<AccessCode> found = accessCodeRepository.findByCode("EC2450-TEST-999");
        assertTrue(found.isPresent());
        assertFalse(found.get().isUsed());

        int unusedBefore = accessCodeRepository.countUnusedBySessionId(2L);
        assertTrue(accessCodeRepository.markUsedIfUnused(2L, "EC2450-TEST-999"));
        assertFalse(accessCodeRepository.markUsedIfUnused(2L, "EC2450-TEST-999"));
        assertEquals(unusedBefore - 1, accessCodeRepository.countUnusedBySessionId(2L));

        // ResponseRepository anonymous persistence
        Response response = Response.anonymous(2L, List.of(
                Answer.ofRating(1L, 5),
                Answer.ofMultipleChoice(3L, "Appropriate"),
                Answer.ofText(10L, "Helpful algorithms labs")
        ));
        responseRepository.save(response);
        assertEquals(1, responseRepository.countBySessionId(2L));
        List<Response> session2Responses = responseRepository.findBySessionId(2L);
        assertEquals(1, session2Responses.size());
        assertEquals(3, session2Responses.get(0).getAnswers().size());
    }

    @Test
    void moduleAndLecturerDeletionHonorsFeedbackSessionReferences() throws Exception {
        assertThrows(DataAccessException.class, () -> moduleRepository.deleteById(1L));
        assertThrows(DataAccessException.class, () -> lecturerRepository.deleteById(1L));

        jdbcTemplate.update(
                "INSERT INTO modules (code, name, level, department, active) VALUES (?, ?, ?, ?, ?)",
                "EC4999", "Disposable Module", 4, "EEE", 1);
        Long moduleId = jdbcTemplate.queryForObject(
                "SELECT id FROM modules WHERE code = ?", Long.class, "EC4999");
        moduleRepository.deleteById(moduleId);
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM modules WHERE id = ?", Integer.class, moduleId));

        jdbcTemplate.update(
                "INSERT INTO lecturers (staff_id, full_name, email, department, active) VALUES (?, ?, ?, ?, ?)",
                "SLIIT-LIC-999", "Disposable Lecturer", "disposable.lecturer@sliit.example.lk", "EEE", 1);
        Long lecturerId = jdbcTemplate.queryForObject(
                "SELECT id FROM lecturers WHERE staff_id = ?", Long.class, "SLIIT-LIC-999");
        lecturerRepository.deleteById(lecturerId);
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM lecturers WHERE id = ?", Integer.class, lecturerId));
    }
}
