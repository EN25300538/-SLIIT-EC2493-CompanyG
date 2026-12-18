package com.sliit.companyg.feedback.domain;

import java.util.List;
import java.util.Objects;

/**
 * Abstract base class representing a feedback form question.
 * Subclasses implement type-specific validation and polymorphic analysis.
 */
public abstract class Question {

    private Long id;
    private String sectionName;
    private String questionText;
    private boolean mandatory;
    private int displayOrder;
    private boolean active;

    /**
     * Constructs a question with validated core attributes.
     *
     * @param id           database identifier (may be null before persistence)
     * @param sectionName  logical section heading (e.g., "Teaching & Delivery")
     * @param questionText prompt displayed to students
     * @param mandatory    whether an answer is required for submission
     * @param displayOrder non-negative display order within the form
     * @param active       whether the question is currently active
     */
    protected Question(
            Long id,
            String sectionName,
            String questionText,
            boolean mandatory,
            int displayOrder,
            boolean active) {
        this.id = id;
        setSectionName(sectionName);
        setQuestionText(questionText);
        this.mandatory = mandatory;
        setDisplayOrder(displayOrder);
        this.active = active;
    }

    /**
     * Returns the concrete question type.
     *
     * @return {@link QuestionType}
     */
    public abstract QuestionType getQuestionType();

    /**
     * Validates whether the given answer conforms to this question's constraints.
     *
     * @param answer candidate student answer (may be null)
     * @return true if valid for this question (respecting {@link #isMandatory()})
     */
    public abstract boolean isValidAnswer(Answer answer);

    /**
     * Polymorphically analyses all answers belonging to this question.
     *
     * @param answers collection of answers (may contain answers for other questions)
     * @return immutable {@link QuestionAnalysis} summary
     */
    public abstract QuestionAnalysis analyze(List<Answer> answers);

    /**
     * Filters the supplied answer list down to non-null answers targeting this question's ID.
     *
     * @param answers input answers (may be null)
     * @return matching answers in encounter order
     */
    protected List<Answer> filterMatchingAnswers(List<Answer> answers) {
        if (answers == null || answers.isEmpty() || id == null) {
            return List.of();
        }
        return answers.stream()
                .filter(Objects::nonNull)
                .filter(a -> id.equals(a.getQuestionId()))
                .toList();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Question id must be positive");
        }
        this.id = id;
    }

    public String getSectionName() {
        return sectionName;
    }

    public final void setSectionName(String sectionName) {
        if (sectionName == null || sectionName.isBlank()) {
            throw new IllegalArgumentException("sectionName must not be blank");
        }
        this.sectionName = sectionName.trim();
    }

    public String getQuestionText() {
        return questionText;
    }

    public final void setQuestionText(String questionText) {
        if (questionText == null || questionText.isBlank()) {
            throw new IllegalArgumentException("questionText must not be blank");
        }
        this.questionText = questionText.trim();
    }

    public boolean isMandatory() {
        return mandatory;
    }

    public void setMandatory(boolean mandatory) {
        this.mandatory = mandatory;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public final void setDisplayOrder(int displayOrder) {
        if (displayOrder < 0) {
            throw new IllegalArgumentException("displayOrder must be >= 0");
        }
        this.displayOrder = displayOrder;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
