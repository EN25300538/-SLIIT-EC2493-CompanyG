package com.sliit.companyg.feedback.analysis;

import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.MultipleChoiceQuestion;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.QuestionAnalysis;
import com.sliit.companyg.feedback.domain.RatingQuestion;
import com.sliit.companyg.feedback.domain.TextQuestion;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Custom statistical calculator written from scratch (per Section 7 constraints).
 * Computes count, mean, median, mode(s), sample standard deviation, and rating
 * distribution for rating questions, option breakdowns for multiple-choice questions,
 * and anonymous comment lists for free-text questions.
 */
@Component
public class StatisticsCalculator implements AnalysisStrategy {

    @Override
    public QuestionAnalysis analyze(Question question, List<Answer> answers) {
        Objects.requireNonNull(question, "question must not be null");
        List<Answer> matching = filterForQuestion(question.getId(), answers);

        if (question instanceof RatingQuestion rq) {
            return analyzeRating(rq, matching);
        }
        if (question instanceof MultipleChoiceQuestion mcq) {
            return analyzeMultipleChoice(mcq, matching);
        }
        if (question instanceof TextQuestion tq) {
            return analyzeText(tq, matching);
        }
        return question.analyze(matching);
    }

    private QuestionAnalysis analyzeRating(RatingQuestion rq, List<Answer> matching) {
        Map<Integer, Long> distribution = new LinkedHashMap<>();
        for (int r = rq.getMinRating(); r <= rq.getMaxRating(); r++) {
            distribution.put(r, 0L);
        }

        List<Integer> values = new ArrayList<>();
        for (Answer a : matching) {
            Integer v = a.getRatingValue();
            if (v != null && v >= rq.getMinRating() && v <= rq.getMaxRating()) {
                values.add(v);
                distribution.put(v, distribution.get(v) + 1L);
            }
        }

        long count = values.size();
        if (count == 0) {
            return QuestionAnalysis.forRating(rq, 0L, 0.0, 0.0, List.of(), 0.0, distribution);
        }

        sortAscending(values);
        double mean = computeMean(values);
        double median = computeMedian(values);
        List<Integer> modes = computeModes(distribution);
        double stdDev = computeSampleStdDev(values, mean);

        return QuestionAnalysis.forRating(rq, count, mean, median, modes, stdDev, distribution);
    }

    private QuestionAnalysis analyzeMultipleChoice(MultipleChoiceQuestion mcq, List<Answer> matching) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String opt : mcq.getOptions()) {
            counts.put(opt, 0L);
        }

        long total = 0L;
        for (Answer a : matching) {
            String opt = a.getSelectedOption();
            if (opt != null && counts.containsKey(opt.trim())) {
                String key = opt.trim();
                counts.put(key, counts.get(key) + 1L);
                total++;
            }
        }

        Map<String, Double> percentages = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            double pct = total == 0L ? 0.0 : (entry.getValue() * 100.0) / total;
            percentages.put(entry.getKey(), pct);
        }
        return QuestionAnalysis.forMultipleChoice(mcq, total, counts, percentages);
    }

    private QuestionAnalysis analyzeText(TextQuestion tq, List<Answer> matching) {
        List<String> comments = new ArrayList<>();
        for (Answer a : matching) {
            String txt = a.getTextValue();
            if (txt != null && !txt.isBlank()) {
                comments.add(txt.trim());
            }
        }
        return QuestionAnalysis.forText(tq, comments);
    }

    private List<Answer> filterForQuestion(Long questionId, List<Answer> answers) {
        if (questionId == null || answers == null || answers.isEmpty()) {
            return List.of();
        }
        List<Answer> filtered = new ArrayList<>();
        for (Answer a : answers) {
            if (a != null && questionId.equals(a.getQuestionId())) {
                filtered.add(a);
            }
        }
        return filtered;
    }

    private void sortAscending(List<Integer> values) {
        values.sort(Integer::compareTo);
    }

    private double computeMean(List<Integer> values) {
        double sum = 0.0;
        for (int v : values) {
            sum += v;
        }
        return sum / values.size();
    }

    private double computeMedian(List<Integer> sortedValues) {
        int n = sortedValues.size();
        int mid = n / 2;
        if (n % 2 == 0) {
            return (sortedValues.get(mid - 1) + sortedValues.get(mid)) / 2.0;
        }
        return sortedValues.get(mid);
    }

    private List<Integer> computeModes(Map<Integer, Long> distribution) {
        long maxFreq = 0L;
        for (long freq : distribution.values()) {
            if (freq > maxFreq) {
                maxFreq = freq;
            }
        }
        List<Integer> modes = new ArrayList<>();
        if (maxFreq > 0L) {
            for (Map.Entry<Integer, Long> entry : distribution.entrySet()) {
                if (entry.getValue() == maxFreq) {
                    modes.add(entry.getKey());
                }
            }
        }
        return modes;
    }

    private double computeSampleStdDev(List<Integer> values, double mean) {
        if (values.size() <= 1) {
            return 0.0;
        }
        double squaredDiffSum = 0.0;
        for (int v : values) {
            double diff = v - mean;
            squaredDiffSum += diff * diff;
        }
        return Math.sqrt(squaredDiffSum / (values.size() - 1));
    }
}
