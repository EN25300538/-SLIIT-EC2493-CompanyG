package com.sliit.companyg.feedback.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.util.Objects;

/**
 * JDBC implementation of {@link ModuleRepository} backed by SQLite.
 */
@Repository
public class JdbcModuleRepository implements ModuleRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcModuleRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    @Override
    public void deleteById(Long moduleId) throws SQLException {
        Objects.requireNonNull(moduleId, "moduleId must not be null");
        jdbcTemplate.update("DELETE FROM modules WHERE id = ?", moduleId);
    }
}
