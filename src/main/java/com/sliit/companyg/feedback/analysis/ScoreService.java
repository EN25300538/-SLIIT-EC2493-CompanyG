package com.sliit.companyg.feedback.analysis;

import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.QuestionAnalysis;
import com.sliit.companyg.feedback.domain.QuestionType;
import com.sliit.companyg.feedback.domain.exception.InsufficientResponsesException;
import com.sliit.companyg.feedback.repository.ResponseRepository;
import com.sliit.companyg.feedback.repository.SessionRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Computes section-level and overall scores, response rate from enrolment,
 * top 3 strengths, top 3 areas for improvement, and free-text comment summaries
 * after enforcing the configurable minimum-response anonymity threshold.
 */
@Service
public class ScoreService {

    private static final int HIGHLIGHT_LIMIT = 3;

    private final SessionRepository sessionRepository;
    private final ResponseRepository responseRepository;
    private final AppConfig appConfig;
    private final AnalysisStrategy analysisStrategy;
    private final CommentAnalyzer commentAnalyzer;

    public ScoreService(
            SessionRepository sessionRepository,
            ResponseRepository responseRepository,
            AppConfig appConfig,
            AnalysisStrategy analysisStrategy,
            CommentAnalyzer commentAnalyzer) {
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
        this.responseRepository = Objects.requireNonNull(responseRepository, "responseRepository must not be null");
        this.appConfig = Objects.requireNonNull(appConfig, "appConfig must not be null");
        this.analysisStrategy = Objects.requireNonNull(analysisStrategy, "analysisStrategy must not be null");
        this.commentAnalyzer = Objects.requireNonNull(commentAnalyzer, "commentAnalyzer must not be null");
    }

    /**
     * Analyses a feedback session using the configured minimum-response threshold
     * from {@link AppConfig}.
     *
     * @param sessionId target feedback session ID
     * @return immutable {@link SessionAnalysisSummary}
     * @throws InsufficientResponsesException if response count is below threshold
     */
    public SessionAnalysisSummary analyzeSession(Long sessionId) {
        if (sessionId == null || sessionId <= 0) {
            throw new IllegalArgumentException("sessionId must be positive");
        }
        FeedbackSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Feedback session not found: " + sessionId));

        int responseCount = responseRepository.countBySessionId(sessionId);
        session.ensureMinimumResponses(responseCount, appConfig.getMinimumResponseThreshold());

        List<Answer> answers = responseRepository.findAnswersBySessionId(sessionId);
        List<QuestionAnalysis> questionAnalyses = new ArrayList<>();
        List<String> allComments = new ArrayList<>();

        for (Question question : session.getQuestions()) {
            QuestionAnalysis qa = analysisStrategy.analyze(question, answers);
            questionAnalyses.add(qa);
            if (qa.getQuestionType() == QuestionType.TEXT) {
                allComments.addAll(qa.getComments());
            }
        }

        Map<String, Double> sectionScores = computeSectionScores(questionAnalyses);
        double overallScore = computeOverallScore(questionAnalyses);
        List<QuestionAnalysis> topStrengths = selectHighlights(questionAnalyses, true);
        List<QuestionAnalysis> areasForImprovement = selectHighlights(questionAnalyses, false);
        double responseRate = session.calculateResponseRate(responseCount);
        CommentSummary commentSummary = commentAnalyzer.analyze(allComments);

        return new SessionAnalysisSummary(
                session,
                responseCount,
                session.getEnrolmentCount(),
                responseRate,
                overallScore,
                sectionScores,
                questionAnalyses,
                topStrengths,
                areasForImprovement,
                commentSummary);
    }

    private Map<String, Double> computeSectionScores(List<QuestionAnalysis> analyses) {
        Map<String, List<Double>> scoresBySection = new LinkedHashMap<>();
        for (QuestionAnalysis qa : analyses) {
            if (qa.getQuestionType() == QuestionType.RATING && qa.getCount() > 0 && qa.getMean() != null) {
                scoresBySection
                        .computeIfAbsent(qa.getSectionName(), k -> new ArrayList<>())
                        .add(qa.getMean());
            }
        }
        Map<String, Double> sectionAverages = new LinkedHashMap<>();
        for (Map.Entry<String, List<Double>> entry : scoresBySection.entrySet()) {
            sectionAverages.put(entry.getKey(), averageDoubles(entry.getValue()));
        }
        return sectionAverages;
    }

    private double computeOverallScore(List<QuestionAnalysis> analyses) {
        List<Double> means = new ArrayList<>();
        for (QuestionAnalysis qa : analyses) {
            if (qa.getQuestionType() == QuestionType.RATING && qa.getCount() > 0 && qa.getMean() != null) {
                means.add(qa.getMean());
            }
        }
        return averageDoubles(means);
    }

    private List<QuestionAnalysis> selectHighlights(List<QuestionAnalysis> analyses, boolean highestFirst) {
        Comparator<QuestionAnalysis> comparator = Comparator.comparingDouble(QuestionAnalysis::getMean);
        if (highestFirst) {
            comparator = comparator.reversed();
        }
        return analyses.stream()
                .filter(qa -> qa.getQuestionType() == QuestionType.RATING && qa.getCount() > 0 && qa.getMean() != null)
                .sorted(comparator)
                .limit(HIGHLIGHT_LIMIT)
                .toList();
    }

    private double averageDoubles(List<Double> values) {
        if (values.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (double v : values) {
            sum += v;
        }
        return sum / values.size();
    }
}
