package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.AccessCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link AccessCodeRepository} backed by SQLite.
 * Maintains strict separation from responses per Section 8 Anonymity Design.
 */
@Repository
public class JdbcAccessCodeRepository implements AccessCodeRepository {

    private static final String BASE_SELECT = "SELECT id, session_id, code, used FROM access_codes ";

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<AccessCode> rowMapper = (rs, rowNum) -> new AccessCode(
            rs.getLong("id"),
            rs.getLong("session_id"),
            rs.getString("code"),
            rs.getInt("used") == 1);

    public JdbcAccessCodeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    @Override
    public AccessCode save(AccessCode accessCode) {
        Objects.requireNonNull(accessCode, "accessCode must not be null");
        if (accessCode.getId() == null) {
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO access_codes (session_id, code, used) VALUES (?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS);
                ps.setLong(1, accessCode.getSessionId());
                ps.setString(2, accessCode.getCode());
                ps.setInt(3, accessCode.isUsed() ? 1 : 0);
                return ps;
            }, keyHolder);
            Number key = keyHolder.getKey();
            if (key != null) {
                accessCode.setId(key.longValue());
            }
        } else {
            jdbcTemplate.update(
                    "UPDATE access_codes SET session_id = ?, code = ?, used = ? WHERE id = ?",
                    accessCode.getSessionId(),
                    accessCode.getCode(),
                    accessCode.isUsed() ? 1 : 0,
                    accessCode.getId());
        }
        return accessCode;
    }

    @Override
    @Transactional
    public List<AccessCode> saveAll(List<AccessCode> accessCodes) {
        Objects.requireNonNull(accessCodes, "accessCodes must not be null");
        for (AccessCode code : accessCodes) {
            save(code);
        }
        return List.copyOf(accessCodes);
    }

    @Override
    public Optional<AccessCode> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        List<AccessCode> results = jdbcTemplate.query(
                BASE_SELECT + "WHERE code = ?", rowMapper, code.trim());
        return results.stream().findFirst();
    }

    @Override
    public List<AccessCode> findBySessionId(Long sessionId) {
        if (sessionId == null) {
            return List.of();
        }
        return jdbcTemplate.query(
                BASE_SELECT + "WHERE session_id = ? ORDER BY id ASC", rowMapper, sessionId);
    }

    @Override
    public boolean markUsedIfUnused(Long sessionId, String code) {
        if (sessionId == null || code == null || code.isBlank()) {
            return false;
        }
        int updated = jdbcTemplate.update(
                "UPDATE access_codes SET used = 1 WHERE session_id = ? AND code = ? AND used = 0",
                sessionId,
                code.trim());
        return updated == 1;
    }

    @Override
    public int countUnusedBySessionId(Long sessionId) {
        if (sessionId == null) {
            return 0;
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM access_codes WHERE session_id = ? AND used = 0",
                Integer.class,
                sessionId);
        return count == null ? 0 : count;
    }
}
