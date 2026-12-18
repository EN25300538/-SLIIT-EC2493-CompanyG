package com.sliit.companyg.feedback.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Free-text comment question.
 * Polymorphically collects non-blank anonymous comments without identifying metadata.
 */
public class TextQuestion extends Question {

    private int maxLength;

    /**
     * Creates a free-text question with a default maximum length of 1000 characters.
     */
    public TextQuestion(
            Long id,
            String sectionName,
            String questionText,
            boolean mandatory,
            int displayOrder,
            boolean active) {
        this(id, sectionName, questionText, mandatory, displayOrder, active, 1000);
    }

    /**
     * Creates a free-text question with a configurable character limit.
     *
     * @param maxLength positive maximum character length
     */
    public TextQuestion(
            Long id,
            String sectionName,
            String questionText,
            boolean mandatory,
            int displayOrder,
            boolean active,
            int maxLength) {
        super(id, sectionName, questionText, mandatory, displayOrder, active);
        setMaxLength(maxLength);
    }

    public int getMaxLength() {
        return maxLength;
    }

    /**
     * Sets the maximum allowed comment length.
     *
     * @param maxLength positive integer length limit
     */
    public final void setMaxLength(int maxLength) {
        if (maxLength <= 0) {
            throw new IllegalArgumentException("maxLength must be positive");
        }
        this.maxLength = maxLength;
    }

    @Override
    public QuestionType getQuestionType() {
        return QuestionType.TEXT;
    }

    @Override
    public boolean isValidAnswer(Answer answer) {
        if (answer == null || answer.getTextValue() == null || answer.getTextValue().isBlank()) {
            return !isMandatory();
        }
        return answer.getTextValue().trim().length() <= maxLength;
    }

    @Override
    public QuestionAnalysis analyze(List<Answer> answers) {
        List<String> comments = new ArrayList<>();
        for (Answer answer : filterMatchingAnswers(answers)) {
            String text = answer.getTextValue();
            if (text != null && !text.isBlank()) {
                comments.add(text.trim());
            }
        }
        return QuestionAnalysis.forText(this, comments);
    }
}
