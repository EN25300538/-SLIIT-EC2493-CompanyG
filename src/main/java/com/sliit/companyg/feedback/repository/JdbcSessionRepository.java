package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.Lecturer;
import com.sliit.companyg.feedback.domain.Module;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.Semester;
import com.sliit.companyg.feedback.domain.SessionStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link SessionRepository} backed by SQLite.
 */
@Repository
public class JdbcSessionRepository implements SessionRepository {

    private static final String SESSION_SELECT = """
            SELECT fs.id AS s_id, fs.title AS s_title, fs.open_date AS s_open_date,
                   fs.close_date AS s_close_date, fs.enrolment_count AS s_enrolment_count,
                   fs.status AS s_status, fs.qr_token AS s_qr_token,
                   m.id AS m_id, m.code AS m_code, m.name AS m_name, m.level AS m_level,
                   m.department AS m_department, m.active AS m_active,
                   l.id AS l_id, l.staff_id AS l_staff_id, l.full_name AS l_full_name,
                   l.email AS l_email, l.department AS l_department, l.active AS l_active,
                   sem.id AS sem_id, sem.code AS sem_code, sem.name AS sem_name,
                   sem.start_date AS sem_start_date, sem.end_date AS sem_end_date, sem.active AS sem_active
            FROM feedback_sessions fs
            INNER JOIN modules m ON m.id = fs.module_id
            INNER JOIN lecturers l ON l.id = fs.lecturer_id
            INNER JOIN semesters sem ON sem.id = fs.semester_id
            """;

    private final JdbcTemplate jdbcTemplate;
    private final QuestionRepository questionRepository;
    private final RowMapper<FeedbackSession> rowMapper = this::mapRow;

    public JdbcSessionRepository(JdbcTemplate jdbcTemplate, QuestionRepository questionRepository) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
        this.questionRepository = Objects.requireNonNull(questionRepository, "questionRepository must not be null");
    }

    @Override
    public Optional<FeedbackSession> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        List<FeedbackSession> results = jdbcTemplate.query(SESSION_SELECT + "WHERE fs.id = ?", rowMapper, id);
        return results.stream().findFirst();
    }

    @Override
    public Optional<FeedbackSession> findByQrToken(String qrToken) {
        if (qrToken == null || qrToken.isBlank()) {
            return Optional.empty();
        }
        List<FeedbackSession> results = jdbcTemplate.query(
                SESSION_SELECT + "WHERE fs.qr_token = ?", rowMapper, qrToken.trim());
        return results.stream().findFirst();
    }

    @Override
    public List<FeedbackSession> findAll() {
        return jdbcTemplate.query(SESSION_SELECT + "ORDER BY fs.open_date DESC, fs.id ASC", rowMapper);
    }

    @Override
    public List<FeedbackSession> findByStatus(SessionStatus status) {
        Objects.requireNonNull(status, "status must not be null");
        return jdbcTemplate.query(
                SESSION_SELECT + "WHERE fs.status = ? ORDER BY fs.open_date DESC, fs.id ASC",
                rowMapper,
                status.name());
    }

    @Override
    @Transactional
    public FeedbackSession save(FeedbackSession session) {
        Objects.requireNonNull(session, "session must not be null");
        Long moduleId = requirePersistedId(session.getModule().getId(), "module");
        Long lecturerId = requirePersistedId(session.getLecturer().getId(), "lecturer");
        Long semesterId = requirePersistedId(session.getSemester().getId(), "semester");

        if (session.getId() == null) {
            String sql = """
                    INSERT INTO feedback_sessions
                    (module_id, lecturer_id, semester_id, title, open_date, close_date, enrolment_count, status, qr_token)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                ps.setLong(1, moduleId);
                ps.setLong(2, lecturerId);
                ps.setLong(3, semesterId);
                ps.setString(4, session.getTitle());
                ps.setString(5, session.getOpenDate().toString());
                ps.setString(6, session.getCloseDate().toString());
                ps.setInt(7, session.getEnrolmentCount());
                ps.setString(8, session.getStatus().name());
                ps.setString(9, session.getQrToken());
                return ps;
            }, keyHolder);
            Number key = keyHolder.getKey();
            if (key != null) {
                session.setId(key.longValue());
            }
        } else {
            String sql = """
                    UPDATE feedback_sessions
                    SET module_id = ?, lecturer_id = ?, semester_id = ?, title = ?,
                        open_date = ?, close_date = ?, enrolment_count = ?, status = ?, qr_token = ?
                    WHERE id = ?
                    """;
            jdbcTemplate.update(
                    sql,
                    moduleId,
                    lecturerId,
                    semesterId,
                    session.getTitle(),
                    session.getOpenDate().toString(),
                    session.getCloseDate().toString(),
                    session.getEnrolmentCount(),
                    session.getStatus().name(),
                    session.getQrToken(),
                    session.getId());
        }

        syncSessionQuestions(session);
        return session;
    }

    @Override
    public void updateStatus(Long sessionId, SessionStatus status) {
        if (sessionId == null || status == null) {
            throw new IllegalArgumentException("sessionId and status must not be null");
        }
        jdbcTemplate.update("UPDATE feedback_sessions SET status = ? WHERE id = ?", status.name(), sessionId);
    }

    @Override
    @Transactional
    public void deleteById(int sessionId) {
        jdbcTemplate.update(
                "DELETE FROM response_answers WHERE response_id IN (SELECT id FROM responses WHERE session_id = ?)",
                sessionId);
        jdbcTemplate.update("DELETE FROM responses WHERE session_id = ?", sessionId);
        jdbcTemplate.update("DELETE FROM access_codes WHERE session_id = ?", sessionId);
        jdbcTemplate.update("DELETE FROM session_questions WHERE session_id = ?", sessionId);
        jdbcTemplate.update("DELETE FROM reports WHERE session_id = ?", sessionId);
        jdbcTemplate.update("DELETE FROM feedback_sessions WHERE id = ?", sessionId);
    }

    private void syncSessionQuestions(FeedbackSession session) {
        if (session.getId() == null || session.getQuestions().isEmpty()) {
            return;
        }
        jdbcTemplate.update("DELETE FROM session_questions WHERE session_id = ?", session.getId());
        int order = 1;
        for (Question q : session.getQuestions()) {
            if (q.getId() != null) {
                int pos = q.getDisplayOrder() > 0 ? q.getDisplayOrder() : order;
                questionRepository.assignToSession(session.getId(), q.getId(), pos);
                order++;
            }
        }
    }

    private Long requirePersistedId(Long id, String entityName) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Persisted " + entityName + " id is required before saving session");
        }
        return id;
    }

    private FeedbackSession mapRow(ResultSet rs, int rowNum) throws SQLException {
        long sessionId = rs.getLong("s_id");

        Module module = new Module(
                rs.getLong("m_id"),
                rs.getString("m_code"),
                rs.getString("m_name"),
                rs.getInt("m_level"),
                rs.getString("m_department"),
                rs.getInt("m_active") == 1);

        Lecturer lecturer = new Lecturer(
                rs.getLong("l_id"),
                rs.getString("l_staff_id"),
                rs.getString("l_full_name"),
                rs.getString("l_email"),
                rs.getString("l_department"),
                rs.getInt("l_active") == 1);

        Semester semester = new Semester(
                rs.getLong("sem_id"),
                rs.getString("sem_code"),
                rs.getString("sem_name"),
                LocalDate.parse(rs.getString("sem_start_date")),
                LocalDate.parse(rs.getString("sem_end_date")),
                rs.getInt("sem_active") == 1);

        List<Question> questions = questionRepository.findBySessionId(sessionId);

        return new FeedbackSession(
                sessionId,
                module,
                lecturer,
                semester,
                rs.getString("s_title"),
                LocalDate.parse(rs.getString("s_open_date")),
                LocalDate.parse(rs.getString("s_close_date")),
                rs.getInt("s_enrolment_count"),
                SessionStatus.valueOf(rs.getString("s_status")),
                rs.getString("s_qr_token"),
                questions);
    }
}
