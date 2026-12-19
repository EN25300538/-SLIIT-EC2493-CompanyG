package com.sliit.companyg.feedback.analysis;

import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.QuestionAnalysis;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable session-level analysis summary produced by {@link ScoreService}.
 */
public final class SessionAnalysisSummary {

    private final FeedbackSession session;
    private final int responseCount;
    private final int enrolmentCount;
    private final double responseRate;
    private final double overallScore;
    private final Map<String, Double> sectionScores;
    private final List<QuestionAnalysis> questionAnalyses;
    private final List<QuestionAnalysis> topStrengths;
    private final List<QuestionAnalysis> areasForImprovement;
    private final CommentSummary commentSummary;

    public SessionAnalysisSummary(
            FeedbackSession session,
            int responseCount,
            int enrolmentCount,
            double responseRate,
            double overallScore,
            Map<String, Double> sectionScores,
            List<QuestionAnalysis> questionAnalyses,
            List<QuestionAnalysis> topStrengths,
            List<QuestionAnalysis> areasForImprovement,
            CommentSummary commentSummary) {
        this.session = Objects.requireNonNull(session, "session must not be null");
        this.responseCount = responseCount;
        this.enrolmentCount = enrolmentCount;
        this.responseRate = responseRate;
        this.overallScore = overallScore;
        this.sectionScores = sectionScores == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(sectionScores));
        this.questionAnalyses = questionAnalyses == null ? List.of() : List.copyOf(questionAnalyses);
        this.topStrengths = topStrengths == null ? List.of() : List.copyOf(topStrengths);
        this.areasForImprovement = areasForImprovement == null ? List.of() : List.copyOf(areasForImprovement);
        this.commentSummary = Objects.requireNonNull(commentSummary, "commentSummary must not be null");
    }

    public FeedbackSession getSession() {
        return session;
    }

    public int getResponseCount() {
        return responseCount;
    }

    public int getEnrolmentCount() {
        return enrolmentCount;
    }

    public double getResponseRate() {
        return responseRate;
    }

    public double getOverallScore() {
        return overallScore;
    }

    public Map<String, Double> getSectionScores() {
        return sectionScores;
    }

    public List<QuestionAnalysis> getQuestionAnalyses() {
        return questionAnalyses;
    }

    public List<QuestionAnalysis> getTopStrengths() {
        return topStrengths;
    }

    public List<QuestionAnalysis> getAreasForImprovement() {
        return areasForImprovement;
    }

    public CommentSummary getCommentSummary() {
        return commentSummary;
    }
}
