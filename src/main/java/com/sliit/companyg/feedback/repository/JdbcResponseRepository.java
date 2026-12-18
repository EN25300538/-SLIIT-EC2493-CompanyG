package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.Response;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * JDBC implementation of {@link ResponseRepository} backed by SQLite.
 * Strictly enforces Section 8 Anonymity Design: inserts only random UUIDs,
 * session IDs, optional date-only strings, and answers.
 */
@Repository
public class JdbcResponseRepository implements ResponseRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcResponseRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    @Override
    @Transactional
    public Response save(Response response) {
        Objects.requireNonNull(response, "response must not be null");
        String dateText = response.getSubmissionDate() == null ? null : response.getSubmissionDate().toString();
        jdbcTemplate.update(
                "INSERT INTO responses (id, session_id, submission_date) VALUES (?, ?, ?)",
                response.getId(),
                response.getSessionId(),
                dateText);

        String answerSql = """
                INSERT INTO response_answers (response_id, question_id, rating_value, selected_option, text_value)
                VALUES (?, ?, ?, ?, ?)
                """;
        jdbcTemplate.batchUpdate(
                answerSql,
                response.getAnswers(),
                response.getAnswers().size(),
                (ps, answer) -> {
                    ps.setString(1, response.getId());
                    ps.setLong(2, answer.getQuestionId());
                    if (answer.getRatingValue() == null) {
                        ps.setNull(3, java.sql.Types.INTEGER);
                    } else {
                        ps.setInt(3, answer.getRatingValue());
                    }
                    ps.setString(4, answer.getSelectedOption());
                    ps.setString(5, answer.getTextValue());
                });

        return response;
    }

    @Override
    public List<Response> findBySessionId(Long sessionId) {
        if (sessionId == null) {
            return List.of();
        }
        Map<String, LocalDate> responseDates = new LinkedHashMap<>();
        jdbcTemplate.query(
                "SELECT id, submission_date FROM responses WHERE session_id = ? ORDER BY id ASC",
                rs -> {
                    String id = rs.getString("id");
                    String rawDate = rs.getString("submission_date");
                    LocalDate date = rawDate == null || rawDate.isBlank() ? null : LocalDate.parse(rawDate);
                    responseDates.put(id, date);
                },
                sessionId);

        if (responseDates.isEmpty()) {
            return List.of();
        }

        Map<String, List<Answer>> answersByResponse = new LinkedHashMap<>();
        for (String id : responseDates.keySet()) {
            answersByResponse.put(id, new ArrayList<>());
        }

        String answersSql = """
                SELECT ra.response_id, ra.question_id, ra.rating_value, ra.selected_option, ra.text_value
                FROM response_answers ra
                INNER JOIN responses r ON r.id = ra.response_id
                WHERE r.session_id = ?
                ORDER BY ra.id ASC
                """;
        jdbcTemplate.query(answersSql, rs -> {
            String responseId = rs.getString("response_id");
            List<Answer> bucket = answersByResponse.get(responseId);
            if (bucket != null) {
                bucket.add(mapAnswer(rs));
            }
        }, sessionId);

        List<Response> results = new ArrayList<>(responseDates.size());
        for (Map.Entry<String, LocalDate> entry : responseDates.entrySet()) {
            List<Answer> answers = answersByResponse.get(entry.getKey());
            if (!answers.isEmpty()) {
                results.add(Response.of(entry.getKey(), sessionId, entry.getValue(), answers));
            }
        }
        return List.copyOf(results);
    }

    @Override
    public int countBySessionId(Long sessionId) {
        if (sessionId == null) {
            return 0;
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM responses WHERE session_id = ?",
                Integer.class,
                sessionId);
        return count == null ? 0 : count;
    }

    @Override
    public List<Answer> findAnswersBySessionId(Long sessionId) {
        if (sessionId == null) {
            return List.of();
        }
        String sql = """
                SELECT ra.question_id, ra.rating_value, ra.selected_option, ra.text_value
                FROM response_answers ra
                INNER JOIN responses r ON r.id = ra.response_id
                WHERE r.session_id = ?
                ORDER BY ra.question_id ASC, ra.id ASC
                """;
        return jdbcTemplate.query(sql, (rs, rowNum) -> mapAnswer(rs), sessionId);
    }

    private Answer mapAnswer(ResultSet rs) throws SQLException {
        long questionId = rs.getLong("question_id");
        Object rawRating = rs.getObject("rating_value");
        Integer ratingValue = rawRating == null ? null : ((Number) rawRating).intValue();
        String selectedOption = rs.getString("selected_option");
        String textValue = rs.getString("text_value");
        return Answer.of(questionId, ratingValue, selectedOption, textValue);
    }
}
