package com.sliit.companyg.feedback.security;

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
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link UserRepository} backed by SQLite.
 */
@Repository
public class JdbcUserRepository implements UserRepository {

    private static final String BASE_SELECT = """
            SELECT id, username, password_hash, salt, full_name, email, role, lecturer_id, active
            FROM users
            """;

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<User> rowMapper = this::mapRow;

    public JdbcUserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    @Override
    public Optional<User> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        List<User> results = jdbcTemplate.query(BASE_SELECT + "WHERE id = ?", rowMapper, id);
        return results.stream().findFirst();
    }

    @Override
    public Optional<User> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        List<User> results = jdbcTemplate.query(
                BASE_SELECT + "WHERE LOWER(username) = LOWER(?)",
                rowMapper,
                username.trim());
        return results.stream().findFirst();
    }

    @Override
    public List<User> findAll() {
        return jdbcTemplate.query(BASE_SELECT + "ORDER BY username ASC", rowMapper);
    }

    @Override
    public User save(User user) {
        Objects.requireNonNull(user, "user must not be null");
        Long lecturerId = user instanceof LecturerInCharge lic ? lic.getLecturerId() : null;

        if (user.getId() == null) {
            String sql = """
                    INSERT INTO users (username, password_hash, salt, full_name, email, role, lecturer_id, active)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                ps.setString(1, user.getUsername());
                ps.setString(2, user.getPasswordHash());
                ps.setString(3, user.getSalt());
                ps.setString(4, user.getFullName());
                ps.setString(5, user.getEmail());
                ps.setString(6, user.getRole().name());
                if (lecturerId == null) {
                    ps.setNull(7, Types.INTEGER);
                } else {
                    ps.setLong(7, lecturerId);
                }
                ps.setInt(8, user.isActive() ? 1 : 0);
                return ps;
            }, keyHolder);
            Number key = keyHolder.getKey();
            if (key != null) {
                user.setId(key.longValue());
            }
        } else {
            String sql = """
                    UPDATE users
                    SET username = ?, password_hash = ?, salt = ?, full_name = ?,
                        email = ?, role = ?, lecturer_id = ?, active = ?
                    WHERE id = ?
                    """;
            jdbcTemplate.update(
                    sql,
                    user.getUsername(),
                    user.getPasswordHash(),
                    user.getSalt(),
                    user.getFullName(),
                    user.getEmail(),
                    user.getRole().name(),
                    lecturerId,
                    user.isActive() ? 1 : 0,
                    user.getId());
        }
        return user;
    }

    private User mapRow(ResultSet rs, int rowNum) throws SQLException {
        Long id = rs.getLong("id");
        String username = rs.getString("username");
        String passwordHash = rs.getString("password_hash");
        String salt = rs.getString("salt");
        String fullName = rs.getString("full_name");
        String email = rs.getString("email");
        UserRole role = UserRole.valueOf(rs.getString("role"));
        Object rawLecturerId = rs.getObject("lecturer_id");
        Long lecturerId = rawLecturerId == null ? null : ((Number) rawLecturerId).longValue();
        boolean active = rs.getInt("active") == 1;

        return switch (role) {
            case ADMIN -> new Administrator(id, username, passwordHash, salt, fullName, email, active);
            case DEAN -> new Dean(id, username, passwordHash, salt, fullName, email, active);
            case LIC -> new LecturerInCharge(id, username, passwordHash, salt, fullName, email, lecturerId, active);
        };
    }
}
