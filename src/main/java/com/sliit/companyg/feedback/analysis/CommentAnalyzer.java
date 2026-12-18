package com.sliit.companyg.feedback.analysis;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyses anonymous free-text comments for keyword frequency and basic
 * positive/negative/neutral sentiment tagging using a custom word list
 * ({@code sentiment-words.txt}).
 */
@Service
public class CommentAnalyzer {

    private static final String DEFAULT_WORD_LIST = "sentiment-words.txt";
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-z]+(?:-[a-z]+)*");
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "been", "being", "but", "by",
            "could", "did", "do", "does", "for", "from", "had", "has", "have", "how",
            "in", "into", "is", "it", "its", "more", "most", "much", "my", "no", "not",
            "of", "on", "or", "our", "out", "over", "should", "so", "some", "such",
            "than", "that", "the", "their", "them", "then", "there", "these", "they",
            "this", "those", "to", "too", "very", "was", "we", "were", "what", "when",
            "which", "while", "who", "will", "with", "would", "you", "your"
    );

    private final Set<String> positiveWords;
    private final Set<String> negativeWords;

    /**
     * Spring-managed constructor loading word lists from {@code sentiment-words.txt}.
     */
    @Autowired
    public CommentAnalyzer() {
        this(DEFAULT_WORD_LIST);
    }

    /**
     * Loads positive and negative word lists from a classpath resource.
     *
     * @param classpathResource resource path (e.g., {@code "sentiment-words.txt"})
     */
    public CommentAnalyzer(String classpathResource) {
        Set<String> pos = new HashSet<>();
        Set<String> neg = new HashSet<>();
        loadWordList(classpathResource, pos, neg);
        this.positiveWords = Set.copyOf(pos);
        this.negativeWords = Set.copyOf(neg);
    }

    /**
     * Constructs an analyzer with explicit positive and negative word sets (for unit testing).
     */
    public CommentAnalyzer(Set<String> positiveWords, Set<String> negativeWords) {
        this.positiveWords = positiveWords == null ? Set.of() : Set.copyOf(normalizeSet(positiveWords));
        this.negativeWords = negativeWords == null ? Set.of() : Set.copyOf(normalizeSet(negativeWords));
    }

    /**
     * Analyses anonymous comments, returning keyword frequencies and sentiment tags.
     *
     * @param comments raw anonymous comment strings
     * @return immutable {@link CommentSummary}
     */
    public CommentSummary analyze(List<String> comments) {
        if (comments == null || comments.isEmpty()) {
            return new CommentSummary(0, 0, 0, 0, Map.of(), List.of());
        }

        Map<String, Long> wordCounts = new HashMap<>();
        List<CommentSummary.TaggedComment> tagged = new ArrayList<>();
        int posTotal = 0;
        int negTotal = 0;
        int neuTotal = 0;

        for (String raw : comments) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String cleaned = raw.trim();
            List<String> tokens = tokenize(cleaned);

            int posHits = 0;
            int negHits = 0;
            for (String token : tokens) {
                if (positiveWords.contains(token)) {
                    posHits++;
                } else if (negativeWords.contains(token)) {
                    negHits++;
                }
                if (!STOP_WORDS.contains(token) && token.length() >= 3) {
                    wordCounts.merge(token, 1L, Long::sum);
                }
            }

            SentimentTag sentiment;
            if (posHits > negHits) {
                sentiment = SentimentTag.POSITIVE;
                posTotal++;
            } else if (negHits > posHits) {
                sentiment = SentimentTag.NEGATIVE;
                negTotal++;
            } else {
                sentiment = SentimentTag.NEUTRAL;
                neuTotal++;
            }

            tagged.add(new CommentSummary.TaggedComment(cleaned, sentiment, posHits, negHits));
        }

        Map<String, Long> sortedKeywords = new LinkedHashMap<>();
        wordCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(e -> sortedKeywords.put(e.getKey(), e.getValue()));

        return new CommentSummary(
                tagged.size(),
                posTotal,
                negTotal,
                neuTotal,
                sortedKeywords,
                tagged);
    }

    private List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return tokens;
    }

    private void loadWordList(String resourceName, Set<String> pos, Set<String> neg) {
        try (InputStream in = CommentAnalyzer.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (in == null) {
                throw new IllegalStateException("Sentiment word list resource not found: " + resourceName);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String section = "";
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }
                    if ("[POSITIVE]".equalsIgnoreCase(trimmed)) {
                        section = "POSITIVE";
                    } else if ("[NEGATIVE]".equalsIgnoreCase(trimmed)) {
                        section = "NEGATIVE";
                    } else if ("POSITIVE".equals(section)) {
                        pos.add(trimmed.toLowerCase(Locale.ROOT));
                    } else if ("NEGATIVE".equals(section)) {
                        neg.add(trimmed.toLowerCase(Locale.ROOT));
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load sentiment word list: " + resourceName, e);
        }
    }

    private Set<String> normalizeSet(Set<String> input) {
        Set<String> normalized = new HashSet<>();
        for (String s : input) {
            if (s != null && !s.isBlank()) {
                normalized.add(s.trim().toLowerCase(Locale.ROOT));
            }
        }
        return normalized;
    }
}
