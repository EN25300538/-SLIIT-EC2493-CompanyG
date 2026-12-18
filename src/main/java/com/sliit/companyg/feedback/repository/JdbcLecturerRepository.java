package com.sliit.companyg.feedback.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.util.Objects;

/**
 * JDBC implementation of {@link LecturerRepository} backed by SQLite.
 */
@Repository
public class JdbcLecturerRepository implements LecturerRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcLecturerRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    @Override
    public void deleteById(Long lecturerId) throws SQLException {
        Objects.requireNonNull(lecturerId, "lecturerId must not be null");
        jdbcTemplate.update("DELETE FROM lecturers WHERE id = ?", lecturerId);
    }
}
