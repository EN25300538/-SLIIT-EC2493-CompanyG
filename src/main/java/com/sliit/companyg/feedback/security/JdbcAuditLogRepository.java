package com.sliit.companyg.feedback.security;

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


@Repository
public class JdbcAuditLogRepository implements AuditLogRepository {

    private static final String BASE_SELECT = """
            SELECT id, report_id, actor_username, actor_role, action, details, occurred_at
            FROM audit_logs
            """;

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<AuditLog> rowMapper = (rs, rowNum) -> {
        Object rawReportId = rs.getObject("report_id");
        Long reportId = rawReportId == null ? null : ((Number) rawReportId).longValue();
        return AuditLog.of(
                rs.getLong("id"),
                reportId,
                rs.getString("actor_username"),
                UserRole.valueOf(rs.getString("actor_role")),
                rs.getString("action"),
                rs.getString("details"),
                LocalDateTime.parse(rs.getString("occurred_at")));
    };

    public JdbcAuditLogRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    @Override
    public AuditLog save(AuditLog auditLog) {
        Objects.requireNonNull(auditLog, "auditLog must not be null");
        String sql = """
                INSERT INTO audit_logs (report_id, actor_username, actor_role, action, details, occurred_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            if (auditLog.getReportId() == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setLong(1, auditLog.getReportId());
            }
            ps.setString(2, auditLog.getActorUsername());
            ps.setString(3, auditLog.getActorRole().name());
            ps.setString(4, auditLog.getAction());
            if (auditLog.getDetails() == null) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, auditLog.getDetails());
            }
            ps.setString(6, auditLog.getOccurredAt().toString());
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        Long generatedId = key != null ? key.longValue() : auditLog.getId();
        return AuditLog.of(
                generatedId,
                auditLog.getReportId(),
                auditLog.getActorUsername(),
                auditLog.getActorRole(),
                auditLog.getAction(),
                auditLog.getDetails(),
                auditLog.getOccurredAt());
    }

    @Override
    public List<AuditLog> findByReportId(Long reportId) {
        if (reportId == null) {
            return List.of();
        }
        return jdbcTemplate.query(
                BASE_SELECT + "WHERE report_id = ? ORDER BY occurred_at DESC, id DESC",
                rowMapper,
                reportId);
    }

    @Override
    public List<AuditLog> findAll() {
        return jdbcTemplate.query(BASE_SELECT + "ORDER BY occurred_at DESC, id DESC", rowMapper);
    }
}
