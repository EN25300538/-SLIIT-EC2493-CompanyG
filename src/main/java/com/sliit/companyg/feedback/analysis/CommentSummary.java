package com.sliit.companyg.feedback.analysis;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable summary of anonymous free-text comments, keyword frequencies,
 * and positive/negative/neutral sentiment counts.
 */
public final class CommentSummary {

    /**
     * Immutable sentiment-tagged anonymous comment.
     */
    public static final class TaggedComment {
        private final String text;
        private final SentimentTag sentiment;
        private final int positiveMatches;
        private final int negativeMatches;

        public TaggedComment(String text, SentimentTag sentiment, int positiveMatches, int negativeMatches) {
            this.text = Objects.requireNonNull(text, "text must not be null");
            this.sentiment = Objects.requireNonNull(sentiment, "sentiment must not be null");
            this.positiveMatches = positiveMatches;
            this.negativeMatches = negativeMatches;
        }

        public String getText() {
            return text;
        }

        public SentimentTag getSentiment() {
            return sentiment;
        }

        public int getPositiveMatches() {
            return positiveMatches;
        }

        public int getNegativeMatches() {
            return negativeMatches;
        }
    }

    private final int totalComments;
    private final int positiveCount;
    private final int negativeCount;
    private final int neutralCount;
    private final Map<String, Long> keywordFrequencies;
    private final List<TaggedComment> taggedComments;

    public CommentSummary(
            int totalComments,
            int positiveCount,
            int negativeCount,
            int neutralCount,
            Map<String, Long> keywordFrequencies,
            List<TaggedComment> taggedComments) {
        this.totalComments = totalComments;
        this.positiveCount = positiveCount;
        this.negativeCount = negativeCount;
        this.neutralCount = neutralCount;
        this.keywordFrequencies = keywordFrequencies == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(keywordFrequencies));
        this.taggedComments = taggedComments == null ? List.of() : List.copyOf(taggedComments);
    }

    public int getTotalComments() {
        return totalComments;
    }

    public int getPositiveCount() {
        return positiveCount;
    }

    public int getNegativeCount() {
        return negativeCount;
    }

    public int getNeutralCount() {
        return neutralCount;
    }

    public Map<String, Long> getKeywordFrequencies() {
        return keywordFrequencies;
    }

    public List<TaggedComment> getTaggedComments() {
        return taggedComments;
    }
}
