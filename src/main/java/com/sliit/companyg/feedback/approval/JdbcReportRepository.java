package com.sliit.companyg.feedback.approval;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link ReportRepository} backed by SQLite.
 */
@Repository
public class JdbcReportRepository implements ReportRepository {

    private static final String BASE_SELECT = """
            SELECT id, session_id, status, file_path, file_name, reviewed_by, review_comment,
                   reviewed_at, delivery_status, delivery_attempts, created_at,
                   (SELECT full_name FROM users WHERE users.id = reports.reviewed_by) AS reviewer_name
            FROM reports
            """;

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<Report> rowMapper = (rs, rowNum) -> {
        Object rawReviewer = rs.getObject("reviewed_by");
        Long reviewedBy = rawReviewer == null ? null : ((Number) rawReviewer).longValue();
        String rawReviewedAt = rs.getString("reviewed_at");
        LocalDateTime reviewedAt = rawReviewedAt == null || rawReviewedAt.isBlank()
                ? null : LocalDateTime.parse(rawReviewedAt);
        Report report = new Report(
                rs.getLong("id"),
                rs.getLong("session_id"),
                ReportStatus.valueOf(rs.getString("status")),
                rs.getString("file_path"),
                rs.getString("file_name"),
                reviewedBy,
                rs.getString("review_comment"),
                reviewedAt,
                DeliveryStatus.valueOf(rs.getString("delivery_status")),
                rs.getInt("delivery_attempts"),
                LocalDateTime.parse(rs.getString("created_at")));
        report.setReviewerName(rs.getString("reviewer_name"));
        return report;
    };

    public JdbcReportRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    @Override
    public Optional<Report> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return jdbcTemplate.query(BASE_SELECT + "WHERE id = ?", rowMapper, id).stream().findFirst();
    }

    @Override
    public Optional<Report> findBySessionId(Long sessionId) {
        if (sessionId == null) {
            return Optional.empty();
        }
        return jdbcTemplate.query(
                BASE_SELECT + "WHERE session_id = ? ORDER BY id DESC", rowMapper, sessionId)
                .stream().findFirst();
    }

    @Override
    public List<Report> findByStatus(ReportStatus status) {
        Objects.requireNonNull(status, "status must not be null");
        return jdbcTemplate.query(
                BASE_SELECT + "WHERE status = ? ORDER BY created_at DESC, id DESC",
                rowMapper,
                status.name());
    }

    @Override
    public List<Report> findAll() {
        return jdbcTemplate.query(BASE_SELECT + "ORDER BY created_at DESC, id DESC", rowMapper);
    }

    @Override
    public Report save(Report report) {
        Objects.requireNonNull(report, "report must not be null");
        if (report.getId() == null) {
            String sql = """
                    INSERT INTO reports
                    (session_id, status, file_path, file_name, reviewed_by, review_comment,
                     reviewed_at, delivery_status, delivery_attempts, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                ps.setLong(1, report.getSessionId());
                ps.setString(2, report.getStatus().name());
                ps.setString(3, report.getFilePath());
                ps.setString(4, report.getFileName());
                if (report.getReviewedBy() == null) {
                    ps.setNull(5, Types.INTEGER);
                } else {
                    ps.setLong(5, report.getReviewedBy());
                }
                ps.setString(6, report.getReviewComment());
                ps.setString(7, report.getReviewedAt() == null ? null : report.getReviewedAt().toString());
                ps.setString(8, report.getDeliveryStatus().name());
                ps.setInt(9, report.getDeliveryAttempts());
                ps.setString(10, report.getCreatedAt().toString());
                return ps;
            }, keyHolder);
            Number key = keyHolder.getKey();
            if (key != null) {
                report.setId(key.longValue());
            }
        } else {
            String sql = """
                    UPDATE reports
                    SET session_id = ?, status = ?, file_path = ?, file_name = ?,
                        reviewed_by = ?, review_comment = ?, reviewed_at = ?,
                        delivery_status = ?, delivery_attempts = ?
                    WHERE id = ?
                    """;
            jdbcTemplate.update(
                    sql,
                    report.getSessionId(),
                    report.getStatus().name(),
                    report.getFilePath(),
                    report.getFileName(),
                    report.getReviewedBy(),
                    report.getReviewComment(),
                    report.getReviewedAt() == null ? null : report.getReviewedAt().toString(),
                    report.getDeliveryStatus().name(),
                    report.getDeliveryAttempts(),
                    report.getId());
        }
        return report;
    }
}
