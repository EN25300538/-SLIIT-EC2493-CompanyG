package com.sliit.companyg.feedback.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuestionDomainTest {

    @Test
    void ratingQuestionValidatesAndComputesPolymorphicStatistics() {
        RatingQuestion q = new RatingQuestion(1L, "Teaching", "Clarity of explanations", true, 1, true);
        assertEquals(QuestionType.RATING, q.getQuestionType());
        assertTrue(q.isValidAnswer(Answer.ofRating(1L, 5)));
        assertFalse(q.isValidAnswer(Answer.ofRating(1L, 6)));
        assertFalse(q.isValidAnswer(Answer.ofRating(1L, 0)));
        assertFalse(q.isValidAnswer(null));

        List<Answer> answers = List.of(
                Answer.ofRating(1L, 5),
                Answer.ofRating(1L, 4),
                Answer.ofRating(1L, 4),
                Answer.ofRating(1L, 3),
                Answer.ofRating(2L, 1) // ignored because questionId != 1
        );

        QuestionAnalysis analysis = q.analyze(answers);
        assertEquals(4L, analysis.getCount());
        assertEquals(4.0, analysis.getMean(), 0.0001);
        assertEquals(4.0, analysis.getMedian(), 0.0001);
        assertEquals(List.of(4), analysis.getModes());
        assertEquals(Math.sqrt(2.0 / 3.0), analysis.getStandardDeviation(), 0.0001);
        assertEquals(0L, analysis.getRatingDistribution().get(1));
        assertEquals(1L, analysis.getRatingDistribution().get(3));
        assertEquals(2L, analysis.getRatingDistribution().get(4));
        assertEquals(1L, analysis.getRatingDistribution().get(5));
    }

    @Test
    void ratingQuestionHandlesEmptyAnswersAndEvenMedian() {
        RatingQuestion q = new RatingQuestion(2L, "Content", "Slides quality", false, 2, true);
        assertTrue(q.isValidAnswer(null));

        QuestionAnalysis empty = q.analyze(List.of());
        assertEquals(0L, empty.getCount());
        assertEquals(0.0, empty.getMean());
        assertTrue(empty.getModes().isEmpty());

        QuestionAnalysis twoValues = q.analyze(List.of(
                Answer.ofRating(2L, 2),
                Answer.ofRating(2L, 5)
        ));
        assertEquals(3.5, twoValues.getMedian(), 0.0001);
        assertEquals(List.of(2, 5), twoValues.getModes());
    }

    @Test
    void multipleChoiceQuestionValidatesAndAnalyzesBreakdown() {
        MultipleChoiceQuestion q = new MultipleChoiceQuestion(
                3L, "Workload", "Module workload?", true, 3, true,
                List.of("Light", "Appropriate", "Heavy"));

        assertEquals(QuestionType.MULTIPLE_CHOICE, q.getQuestionType());
        assertTrue(q.isValidAnswer(Answer.ofMultipleChoice(3L, "Appropriate")));
        assertFalse(q.isValidAnswer(Answer.ofMultipleChoice(3L, "Impossible")));
        assertFalse(q.isValidAnswer(null));

        QuestionAnalysis analysis = q.analyze(List.of(
                Answer.ofMultipleChoice(3L, "Appropriate"),
                Answer.ofMultipleChoice(3L, "Appropriate"),
                Answer.ofMultipleChoice(3L, "Heavy"),
                Answer.ofMultipleChoice(3L, "Unknown")
        ));

        assertEquals(3L, analysis.getCount());
        assertEquals(0L, analysis.getOptionCounts().get("Light"));
        assertEquals(2L, analysis.getOptionCounts().get("Appropriate"));
        assertEquals(1L, analysis.getOptionCounts().get("Heavy"));
        assertEquals(66.6667, analysis.getOptionPercentages().get("Appropriate"), 0.01);
    }

    @Test
    void textQuestionValidatesLengthAndCollectsNonBlankComments() {
        TextQuestion optional = new TextQuestion(4L, "Overall", "Comments", false, 4, true, 50);
        assertEquals(QuestionType.TEXT, optional.getQuestionType());
        assertTrue(optional.isValidAnswer(null));
        assertTrue(optional.isValidAnswer(Answer.ofText(4L, "Great labs!")));
        assertFalse(optional.isValidAnswer(Answer.ofText(4L, "x".repeat(51))));

        QuestionAnalysis analysis = optional.analyze(List.of(
                Answer.ofText(4L, "  Great labs!  "),
                Answer.ofText(4L, "   "),
                Answer.ofText(4L, "Needs faster feedback")
        ));
        assertEquals(2L, analysis.getCount());
        assertEquals(List.of("Great labs!", "Needs faster feedback"), analysis.getComments());
    }

    @Test
    void questionSettersRejectInvalidValues() {
        RatingQuestion q = new RatingQuestion(1L, "S", "Text", true, 1, true);
        assertThrows(IllegalArgumentException.class, () -> q.setSectionName("  "));
        assertThrows(IllegalArgumentException.class, () -> q.setQuestionText(""));
        assertThrows(IllegalArgumentException.class, () -> q.setDisplayOrder(-1));
        assertThrows(IllegalArgumentException.class, () -> q.setId(0L));
        assertThrows(IllegalArgumentException.class, () -> q.setRatingBounds(5, 3));
        assertThrows(IllegalArgumentException.class, () -> new MultipleChoiceQuestion(
                1L, "S", "T", true, 1, true, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new TextQuestion(
                1L, "S", "T", true, 1, true, 0));
    }
}
