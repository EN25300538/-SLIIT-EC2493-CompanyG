package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.MultipleChoiceQuestion;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.QuestionType;
import com.sliit.companyg.feedback.domain.RatingQuestion;
import com.sliit.companyg.feedback.domain.TextQuestion;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link QuestionRepository} backed by SQLite.
 */
@Repository
public class JdbcQuestionRepository implements QuestionRepository {

    private static final String OPTION_DELIMITER = "|";

    private static final String BASE_SELECT = """
            SELECT q.id, q.section_name, q.question_text, q.question_type, q.mandatory,
                   q.display_order, q.options, q.min_rating, q.max_rating, q.active
            FROM questions q
            """;

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<Question> rowMapper = this::mapRow;

    public JdbcQuestionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    @Override
    public Optional<Question> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        List<Question> results = jdbcTemplate.query(BASE_SELECT + "WHERE q.id = ?", rowMapper, id);
        return results.stream().findFirst();
    }

    @Override
    public List<Question> findAll() {
        return jdbcTemplate.query(BASE_SELECT + "ORDER BY q.display_order ASC, q.id ASC", rowMapper);
    }

    @Override
    public List<Question> findActive() {
        return jdbcTemplate.query(BASE_SELECT + "WHERE q.active = 1 ORDER BY q.display_order ASC, q.id ASC", rowMapper);
    }

    @Override
    public List<Question> findBySessionId(Long sessionId) {
        if (sessionId == null) {
            return List.of();
        }
        String sql = """
                SELECT q.id, q.section_name, q.question_text, q.question_type, q.mandatory,
                       sq.display_order, q.options, q.min_rating, q.max_rating, q.active
                FROM questions q
                INNER JOIN session_questions sq ON sq.question_id = q.id
                WHERE sq.session_id = ?
                ORDER BY sq.display_order ASC, q.id ASC
                """;
        return jdbcTemplate.query(sql, rowMapper, sessionId);
    }

    @Override
    public Question save(Question question) {
        Objects.requireNonNull(question, "question must not be null");
        String serializedOptions = serializeOptions(question);
        Integer minRating = question instanceof RatingQuestion rq ? rq.getMinRating() : 1;
        Integer maxRating = question instanceof RatingQuestion rq ? rq.getMaxRating() : 5;

        if (question.getId() == null) {
            String sql = """
                    INSERT INTO questions
                    (section_name, question_text, question_type, mandatory, display_order, options, min_rating, max_rating, active)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                ps.setString(1, question.getSectionName());
                ps.setString(2, question.getQuestionText());
                ps.setString(3, question.getQuestionType().name());
                ps.setInt(4, question.isMandatory() ? 1 : 0);
                ps.setInt(5, question.getDisplayOrder());
                if (serializedOptions == null) {
                    ps.setNull(6, Types.VARCHAR);
                } else {
                    ps.setString(6, serializedOptions);
                }
                ps.setInt(7, minRating);
                ps.setInt(8, maxRating);
                ps.setInt(9, question.isActive() ? 1 : 0);
                return ps;
            }, keyHolder);
            Number key = keyHolder.getKey();
            if (key != null) {
                question.setId(key.longValue());
            }
        } else {
            String sql = """
                    UPDATE questions
                    SET section_name = ?, question_text = ?, question_type = ?, mandatory = ?,
                        display_order = ?, options = ?, min_rating = ?, max_rating = ?, active = ?
                    WHERE id = ?
                    """;
            jdbcTemplate.update(
                    sql,
                    question.getSectionName(),
                    question.getQuestionText(),
                    question.getQuestionType().name(),
                    question.isMandatory() ? 1 : 0,
                    question.getDisplayOrder(),
                    serializedOptions,
                    minRating,
                    maxRating,
                    question.isActive() ? 1 : 0,
                    question.getId());
        }
        return question;
    }

    @Override
    public void deactivate(Long id) {
        if (id != null) {
            jdbcTemplate.update("UPDATE questions SET active = 0 WHERE id = ?", id);
        }
    }

    @Override
    public void assignToSession(Long sessionId, Long questionId, int displayOrder) {
        if (sessionId == null || questionId == null) {
            throw new IllegalArgumentException("sessionId and questionId must not be null");
        }
        String sql = """
                INSERT INTO session_questions (session_id, question_id, display_order)
                VALUES (?, ?, ?)
                ON CONFLICT(session_id, question_id) DO UPDATE SET display_order = excluded.display_order
                """;
        jdbcTemplate.update(sql, sessionId, questionId, displayOrder);
    }

    private String serializeOptions(Question question) {
        if (question instanceof MultipleChoiceQuestion mcq) {
            return String.join(OPTION_DELIMITER, mcq.getOptions());
        }
        return null;
    }

    private Question mapRow(ResultSet rs, int rowNum) throws SQLException {
        Long id = rs.getLong("id");
        String sectionName = rs.getString("section_name");
        String questionText = rs.getString("question_text");
        QuestionType type = QuestionType.valueOf(rs.getString("question_type"));
        boolean mandatory = rs.getInt("mandatory") == 1;
        int displayOrder = rs.getInt("display_order");
        boolean active = rs.getInt("active") == 1;

        return switch (type) {
            case RATING -> {
                int minRating = rs.getObject("min_rating") != null ? rs.getInt("min_rating") : 1;
                int maxRating = rs.getObject("max_rating") != null ? rs.getInt("max_rating") : 5;
                yield new RatingQuestion(id, sectionName, questionText, mandatory, displayOrder, active, minRating, maxRating);
            }
            case MULTIPLE_CHOICE -> {
                String rawOptions = rs.getString("options");
                List<String> options = rawOptions == null || rawOptions.isBlank()
                        ? List.of()
                        : Arrays.stream(rawOptions.split("\\|"))
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .toList();
                yield new MultipleChoiceQuestion(id, sectionName, questionText, mandatory, displayOrder, active, options);
            }
            case TEXT -> new TextQuestion(id, sectionName, questionText, mandatory, displayOrder, active);
        };
    }
}
