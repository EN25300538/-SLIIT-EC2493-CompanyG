package com.sliit.companyg.feedback.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Numeric rating-scale question (default 1 to 5).
 * Polymorphically computes count, mean, median, mode(s), sample standard deviation,
 * and rating distribution.
 */
public class RatingQuestion extends Question {

    private int minRating;
    private int maxRating;

    /**
     * Creates a rating question with the standard 1-5 scale.
     */
    public RatingQuestion(
            Long id,
            String sectionName,
            String questionText,
            boolean mandatory,
            int displayOrder,
            boolean active) {
        this(id, sectionName, questionText, mandatory, displayOrder, active, 1, 5);
    }

    /**
     * Creates a rating question with custom inclusive rating bounds.
     *
     * @param minRating minimum allowed rating (must be >= 1)
     * @param maxRating maximum allowed rating (must be > minRating)
     */
    public RatingQuestion(
            Long id,
            String sectionName,
            String questionText,
            boolean mandatory,
            int displayOrder,
            boolean active,
            int minRating,
            int maxRating) {
        super(id, sectionName, questionText, mandatory, displayOrder, active);
        setRatingBounds(minRating, maxRating);
    }

    public int getMinRating() {
        return minRating;
    }

    public int getMaxRating() {
        return maxRating;
    }

    /**
     * Updates the inclusive rating scale bounds after validation.
     *
     * @param minRating minimum allowed rating (>= 1)
     * @param maxRating maximum allowed rating (> minRating)
     */
    public final void setRatingBounds(int minRating, int maxRating) {
        if (minRating < 1 || maxRating <= minRating) {
            throw new IllegalArgumentException(
                    "Invalid rating scale [" + minRating + ", " + maxRating + "]: require 1 <= minRating < maxRating");
        }
        this.minRating = minRating;
        this.maxRating = maxRating;
    }

    @Override
    public QuestionType getQuestionType() {
        return QuestionType.RATING;
    }

    @Override
    public boolean isValidAnswer(Answer answer) {
        if (answer == null || answer.getRatingValue() == null) {
            return !isMandatory();
        }
        int val = answer.getRatingValue();
        return val >= minRating && val <= maxRating;
    }

    @Override
    public QuestionAnalysis analyze(List<Answer> answers) {
        Map<Integer, Long> distribution = new LinkedHashMap<>();
        for (int r = minRating; r <= maxRating; r++) {
            distribution.put(r, 0L);
        }

        List<Integer> values = new ArrayList<>();
        for (Answer answer : filterMatchingAnswers(answers)) {
            Integer rating = answer.getRatingValue();
            if (rating != null && rating >= minRating && rating <= maxRating) {
                values.add(rating);
                distribution.merge(rating, 1L, Long::sum);
            }
        }

        long count = values.size();
        if (count == 0) {
            return QuestionAnalysis.forRating(this, 0L, 0.0, 0.0, List.of(), 0.0, distribution);
        }

        values.sort(Integer::compareTo);
        double sum = 0.0;
        for (int v : values) {
            sum += v;
        }
        double mean = sum / count;

        double median;
        int mid = values.size() / 2;
        if (values.size() % 2 == 0) {
            median = (values.get(mid - 1) + values.get(mid)) / 2.0;
        } else {
            median = values.get(mid);
        }

        long maxFreq = 0L;
        for (long freq : distribution.values()) {
            if (freq > maxFreq) {
                maxFreq = freq;
            }
        }
        List<Integer> modes = new ArrayList<>();
        if (maxFreq > 0) {
            for (Map.Entry<Integer, Long> entry : distribution.entrySet()) {
                if (entry.getValue() == maxFreq) {
                    modes.add(entry.getKey());
                }
            }
        }

        double varianceSum = 0.0;
        for (int v : values) {
            double diff = v - mean;
            varianceSum += diff * diff;
        }
        double stdDev = count > 1 ? Math.sqrt(varianceSum / (count - 1)) : 0.0;

        return QuestionAnalysis.forRating(this, count, mean, median, modes, stdDev, distribution);
    }
}
