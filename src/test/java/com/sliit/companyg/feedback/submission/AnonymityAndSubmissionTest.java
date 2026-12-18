package com.sliit.companyg.feedback.submission;

import com.sliit.companyg.feedback.anonymity.AccessCodeService;
import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.AccessCode;
import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.exception.DuplicateSubmissionException;
import com.sliit.companyg.feedback.domain.exception.InvalidAccessCodeException;
import com.sliit.companyg.feedback.repository.AccessCodeRepository;
import com.sliit.companyg.feedback.repository.JdbcAccessCodeRepository;
import com.sliit.companyg.feedback.repository.JdbcQuestionRepository;
import com.sliit.companyg.feedback.repository.JdbcResponseRepository;
import com.sliit.companyg.feedback.repository.JdbcSessionRepository;
import com.sliit.companyg.feedback.repository.QuestionRepository;
import com.sliit.companyg.feedback.repository.ResponseRepository;
import com.sliit.companyg.feedback.repository.SessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnonymityAndSubmissionTest {

    private AccessCodeService accessCodeService;
    private FeedbackSubmissionService submissionService;
    private ResponseRepository responseRepository;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        Path dbFile = tempDir.resolve("submission-test.db");
        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.enforceForeignKeys(true);
        SQLiteDataSource ds = new SQLiteDataSource(sqliteConfig);
        ds.setUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());
        AppConfig.initializeWithSeedData(ds);

        JdbcTemplate jdbc = new JdbcTemplate(ds);
        QuestionRepository questionRepository = new JdbcQuestionRepository(jdbc);
        SessionRepository sessionRepository = new JdbcSessionRepository(jdbc, questionRepository);
        responseRepository = new JdbcResponseRepository(jdbc);
        AccessCodeRepository accessCodeRepository = new JdbcAccessCodeRepository(jdbc);

        accessCodeService = new AccessCodeService(accessCodeRepository, sessionRepository);
        submissionService = new FeedbackSubmissionService(sessionRepository, accessCodeService, responseRepository);
    }

    @Test
    void generatesBatchAndEnforcesSingleSubmissionWithoutLinkingToResponse() {
        List<AccessCode> batch = accessCodeService.generateBatch(2L, 5);
        assertEquals(5, batch.size());
        String code = batch.get(0).getCode();
        assertTrue(code.startsWith("EC2450-"));

        List<Answer> validAnswers = List.of(
                Answer.ofRating(1L, 5),
                Answer.ofRating(2L, 4),
                Answer.ofMultipleChoice(3L, "Appropriate"),
                Answer.ofRating(4L, 5),
                Answer.ofRating(5L, 5),
                Answer.ofMultipleChoice(6L, "Lab Sessions"),
                Answer.ofRating(7L, 4),
                Answer.ofRating(8L, 4),
                Answer.ofRating(9L, 5),
                Answer.ofText(10L, "Great data structures labs.")
        );

        SubmissionConfirmation confirmation = submissionService.submitFeedback(
                2L, code, validAnswers, LocalDate.of(2026, 12, 8));
        assertEquals("EC2450", confirmation.getModuleCode());
        assertEquals(1, responseRepository.countBySessionId(2L));

        assertThrows(DuplicateSubmissionException.class, () ->
                submissionService.submitFeedback(2L, code, validAnswers, LocalDate.of(2026, 12, 8)));

        assertThrows(InvalidAccessCodeException.class, () ->
                submissionService.submitFeedback(2L, "EC2450-NOPE-0000", validAnswers, LocalDate.of(2026, 12, 8)));
    }

    @Test
    void rejectsMissingMandatoryAnswersWithoutRedeemingAccessCode() {
        int unusedBefore = accessCodeService.getRemainingUnusedCount(2L);
        List<Answer> incomplete = List.of(Answer.ofRating(1L, 5));

        assertThrows(IllegalArgumentException.class, () ->
                submissionService.submitFeedback(2L, "EC2450-B201", incomplete, LocalDate.of(2026, 12, 8)));

        assertEquals(unusedBefore, accessCodeService.getRemainingUnusedCount(2L));
        assertEquals(0, responseRepository.countBySessionId(2L));
    }
}
