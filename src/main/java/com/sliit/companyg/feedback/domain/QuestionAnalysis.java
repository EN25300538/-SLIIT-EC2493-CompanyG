package com.sliit.companyg.feedback.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable analysis result produced polymorphically by {@link Question#analyze(List)}.
 */
public final class QuestionAnalysis {

    private final Long questionId;
    private final String sectionName;
    private final String questionText;
    private final QuestionType questionType;
    private final long count;
    private final Double mean;
    private final Double median;
    private final List<Integer> modes;
    private final Double standardDeviation;
    private final Map<Integer, Long> ratingDistribution;
    private final Map<String, Long> optionCounts;
    private final Map<String, Double> optionPercentages;
    private final List<String> comments;

    private QuestionAnalysis(
            Long questionId,
            String sectionName,
            String questionText,
            QuestionType questionType,
            long count,
            Double mean,
            Double median,
            List<Integer> modes,
            Double standardDeviation,
            Map<Integer, Long> ratingDistribution,
            Map<String, Long> optionCounts,
            Map<String, Double> optionPercentages,
            List<String> comments) {
        this.questionId = questionId;
        this.sectionName = sectionName;
        this.questionText = questionText;
        this.questionType = Objects.requireNonNull(questionType, "questionType must not be null");
        this.count = count;
        this.mean = mean;
        this.median = median;
        this.modes = modes == null ? List.of() : List.copyOf(modes);
        this.standardDeviation = standardDeviation;
        this.ratingDistribution = ratingDistribution == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(ratingDistribution));
        this.optionCounts = optionCounts == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(optionCounts));
        this.optionPercentages = optionPercentages == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(optionPercentages));
        this.comments = comments == null ? List.of() : List.copyOf(comments);
    }

    /**
     * Creates a polymorphic analysis result for a {@link RatingQuestion}.
     */
    public static QuestionAnalysis forRating(
            Question question,
            long count,
            double mean,
            double median,
            List<Integer> modes,
            double standardDeviation,
            Map<Integer, Long> ratingDistribution) {
        return new QuestionAnalysis(
                question.getId(),
                question.getSectionName(),
                question.getQuestionText(),
                QuestionType.RATING,
                count,
                mean,
                median,
                modes,
                standardDeviation,
                ratingDistribution,
                Map.of(),
                Map.of(),
                List.of());
    }

    /**
     * Creates a polymorphic analysis result for a {@link MultipleChoiceQuestion}.
     */
    public static QuestionAnalysis forMultipleChoice(
            Question question,
            long count,
            Map<String, Long> optionCounts,
            Map<String, Double> optionPercentages) {
        return new QuestionAnalysis(
                question.getId(),
                question.getSectionName(),
                question.getQuestionText(),
                QuestionType.MULTIPLE_CHOICE,
                count,
                null,
                null,
                List.of(),
                null,
                Map.of(),
                optionCounts,
                optionPercentages,
                List.of());
    }

    /**
     * Creates a polymorphic analysis result for a {@link TextQuestion}.
     */
    public static QuestionAnalysis forText(Question question, List<String> comments) {
        List<String> safeComments = comments == null ? List.of() : List.copyOf(comments);
        return new QuestionAnalysis(
                question.getId(),
                question.getSectionName(),
                question.getQuestionText(),
                QuestionType.TEXT,
                safeComments.size(),
                null,
                null,
                List.of(),
                null,
                Map.of(),
                Map.of(),
                Map.of(),
                safeComments);
    }

    public Long getQuestionId() {
        return questionId;
    }

    public String getSectionName() {
        return sectionName;
    }

    public String getQuestionText() {
        return questionText;
    }

    public QuestionType getQuestionType() {
        return questionType;
    }

    public long getCount() {
        return count;
    }

    public Double getMean() {
        return mean;
    }

    public Double getMedian() {
        return median;
    }

    public List<Integer> getModes() {
        return modes;
    }

    public Double getStandardDeviation() {
        return standardDeviation;
    }

    public Map<Integer, Long> getRatingDistribution() {
        return ratingDistribution;
    }

    public Map<String, Long> getOptionCounts() {
        return optionCounts;
    }

    public Map<String, Double> getOptionPercentages() {
        return optionPercentages;
    }

    public List<String> getComments() {
        return comments;
    }
}
