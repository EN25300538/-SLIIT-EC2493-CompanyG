package com.sliit.companyg.feedback.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Single-selection multiple-choice question with a fixed list of valid options.
 * Polymorphically computes option counts and percentage breakdown.
 */
public class MultipleChoiceQuestion extends Question {

    private List<String> options;

    /**
     * Creates a multiple-choice question with a non-empty list of allowed options.
     */
    public MultipleChoiceQuestion(
            Long id,
            String sectionName,
            String questionText,
            boolean mandatory,
            int displayOrder,
            boolean active,
            List<String> options) {
        super(id, sectionName, questionText, mandatory, displayOrder, active);
        setOptions(options);
    }

    /**
     * Returns an unmodifiable view of the configured answer options.
     *
     * @return immutable list of option strings
     */
    public List<String> getOptions() {
        return options;
    }

    /**
     * Replaces the allowed options list after validating that it is non-empty
     * and contains no blank entries.
     *
     * @param options non-empty list of option labels
     */
    public final void setOptions(List<String> options) {
        if (options == null || options.isEmpty()) {
            throw new IllegalArgumentException("MultipleChoiceQuestion requires at least one option");
        }
        List<String> cleaned = new ArrayList<>(options.size());
        for (String opt : options) {
            if (opt == null || opt.isBlank()) {
                throw new IllegalArgumentException("MultipleChoiceQuestion options must not be blank");
            }
            String trimmed = opt.trim();
            if (!cleaned.contains(trimmed)) {
                cleaned.add(trimmed);
            }
        }
        this.options = List.copyOf(cleaned);
    }

    @Override
    public QuestionType getQuestionType() {
        return QuestionType.MULTIPLE_CHOICE;
    }

    @Override
    public boolean isValidAnswer(Answer answer) {
        if (answer == null || answer.getSelectedOption() == null || answer.getSelectedOption().isBlank()) {
            return !isMandatory();
        }
        return options.contains(answer.getSelectedOption().trim());
    }

    @Override
    public QuestionAnalysis analyze(List<Answer> answers) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String option : options) {
            counts.put(option, 0L);
        }

        long total = 0L;
        for (Answer answer : filterMatchingAnswers(answers)) {
            String selected = answer.getSelectedOption();
            if (selected != null && counts.containsKey(selected.trim())) {
                counts.merge(selected.trim(), 1L, Long::sum);
                total++;
            }
        }

        Map<String, Double> percentages = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            double pct = total == 0 ? 0.0 : (entry.getValue() * 100.0) / total;
            percentages.put(entry.getKey(), pct);
        }

        return QuestionAnalysis.forMultipleChoice(this, total, counts, percentages);
    }
}
