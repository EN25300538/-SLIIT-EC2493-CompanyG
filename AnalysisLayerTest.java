package com.sliit.companyg.feedback.analysis;

import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.QuestionAnalysis;
import com.sliit.companyg.feedback.domain.RatingQuestion;
import com.sliit.companyg.feedback.domain.exception.InsufficientResponsesException;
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

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnalysisLayerTest {

    private StatisticsCalculator calculator;
    private CommentAnalyzer commentAnalyzer;
    private ScoreService scoreService;

    @BeforeEach
    void setUp(@TempDir Path tempDir) throws IOException {
        Path dbFile = tempDir.resolve("analysis-test.db");
        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.enforceForeignKeys(true);
        SQLiteDataSource ds = new SQLiteDataSource(sqliteConfig);
        ds.setUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());
        AppConfig.initializeWithSeedData(ds);

        JdbcTemplate jdbc = new JdbcTemplate(ds);
        QuestionRepository questionRepository = new JdbcQuestionRepository(jdbc);
        SessionRepository sessionRepository = new JdbcSessionRepository(jdbc, questionRepository);
        ResponseRepository responseRepository = new JdbcResponseRepository(jdbc);
        AppConfig appConfig = AppConfig.loadFromClasspath("application.properties");

        calculator = new StatisticsCalculator();
        commentAnalyzer = new CommentAnalyzer();
        scoreService = new ScoreService(
                sessionRepository, responseRepository, appConfig, calculator, commentAnalyzer);
    }

    @Test
    void statisticsCalculatorComputesRatingMetricsFromScratch() {
        RatingQuestion rq = new RatingQuestion(1L, "Teaching", "Clarity", true, 1, true);
        QuestionAnalysis analysis = calculator.analyze(rq, List.of(
                Answer.ofRating(1L, 5),
                Answer.ofRating(1L, 4),
                Answer.ofRating(1L, 4),
                Answer.ofRating(1L, 3)
        ));

        assertEquals(4L, analysis.getCount());
        assertEquals(4.0, analysis.getMean(), 0.0001);
        assertEquals(4.0, analysis.getMedian(), 0.0001);
        assertEquals(List.of(4), analysis.getModes());
        assertEquals(Math.sqrt(2.0 / 3.0), analysis.getStandardDeviation(), 0.0001);
    }

    @Test
    void commentAnalyzerTagsSentimentsAndKeywordFrequencies() {
        CommentSummary summary = commentAnalyzer.analyze(List.of(
                "Clear lectures and helpful practical labs.",
                "Slow grading feedback and heavy workload.",
                "The timetable was on Tuesday."
        ));

        assertEquals(3, summary.getTotalComments());
        assertEquals(1, summary.getPositiveCount());
        assertEquals(1, summary.getNegativeCount());
        assertEquals(1, summary.getNeutralCount());
        assertTrue(summary.getKeywordFrequencies().containsKey("lectures"));
    }

    @Test
    void scoreServiceComputesSessionSummaryAndEnforcesThreshold() {
        SessionAnalysisSummary summary = scoreService.analyzeSession(1L);
        assertEquals(35, summary.getResponseCount());
        assertEquals(42, summary.getEnrolmentCount());
        assertEquals((35 * 100.0) / 42.0, summary.getResponseRate(), 0.01);
        assertTrue(summary.getOverallScore() > 3.5);
        assertEquals(4, summary.getSectionScores().size());
        assertEquals(3, summary.getTopStrengths().size());
        assertEquals(3, summary.getAreasForImprovement().size());
        assertTrue(summary.getCommentSummary().getTotalComments() >= 25);

        // Session 3 has only 3 responses (< threshold 5)
        InsufficientResponsesException ex = assertThrows(
                InsufficientResponsesException.class,
                () -> scoreService.analyzeSession(3L));
        assertEquals(3, ex.getActualResponses());
        assertEquals(5, ex.getMinimumRequired());
    }
}
