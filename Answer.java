package com.sliit.companyg.feedback.domain;

import java.util.Objects;

/**
 * Immutable value object representing a single student answer to one question.
 * Contains no student, device, or access-code identifiers.
 */
public final class Answer {

    private final Long questionId;
    private final Integer ratingValue;
    private final String selectedOption;
    private final String textValue;

    private Answer(Long questionId, Integer ratingValue, String selectedOption, String textValue) {
        if (questionId == null || questionId <= 0) {
            throw new IllegalArgumentException("questionId must be a positive non-null ID");
        }
        this.questionId = questionId;
        this.ratingValue = ratingValue;
        this.selectedOption = selectedOption == null ? null : selectedOption.trim();
        this.textValue = textValue == null ? null : textValue.trim();
    }

    /**
     * Creates an immutable answer for a rating-scale question.
     *
     * @param questionId  target question identifier
     * @param ratingValue numeric rating value
     * @return immutable {@link Answer}
     */
    public static Answer ofRating(Long questionId, int ratingValue) {
        return new Answer(questionId, ratingValue, null, null);
    }

    /**
     * Creates an immutable answer for a multiple-choice question.
     *
     * @param questionId     target question identifier
     * @param selectedOption selected option text
     * @return immutable {@link Answer}
     */
    public static Answer ofMultipleChoice(Long questionId, String selectedOption) {
        if (selectedOption == null || selectedOption.isBlank()) {
            throw new IllegalArgumentException("selectedOption must not be blank");
        }
        return new Answer(questionId, null, selectedOption, null);
    }

    /**
     * Creates an immutable answer for a free-text question.
     *
     * @param questionId target question identifier
     * @param textValue  free-text comment (may be empty if optional)
     * @return immutable {@link Answer}
     */
    public static Answer ofText(Long questionId, String textValue) {
        return new Answer(questionId, null, null, textValue);
    }

    /**
     * Reconstructs an immutable {@link Answer} from persistence fields.
     *
     * @param questionId     target question identifier
     * @param ratingValue    rating value if rating question, otherwise null
     * @param selectedOption selected option if multiple choice, otherwise null
     * @param textValue      text comment if text question, otherwise null
     * @return immutable {@link Answer}
     */
    public static Answer of(Long questionId, Integer ratingValue, String selectedOption, String textValue) {
        return new Answer(questionId, ratingValue, selectedOption, textValue);
    }

    public Long getQuestionId() {
        return questionId;
    }

    public Integer getRatingValue() {
        return ratingValue;
    }

    public String getSelectedOption() {
        return selectedOption;
    }

    public String getTextValue() {
        return textValue;
    }

    /**
     * Returns true if all answer payload fields are null or blank.
     *
     * @return true when no answer content was provided
     */
    public boolean isEmpty() {
        return ratingValue == null
                && (selectedOption == null || selectedOption.isBlank())
                && (textValue == null || textValue.isBlank());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Answer other)) {
            return false;
        }
        return Objects.equals(questionId, other.questionId)
                && Objects.equals(ratingValue, other.ratingValue)
                && Objects.equals(selectedOption, other.selectedOption)
                && Objects.equals(textValue, other.textValue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(questionId, ratingValue, selectedOption, textValue);
    }

    @Override
    public String toString() {
        return "Answer{" +
                "questionId=" + questionId +
                ", ratingValue=" + ratingValue +
                ", selectedOption='" + selectedOption + '\'' +
                ", textValue='" + textValue + '\'' +
                '}';
    }
}
