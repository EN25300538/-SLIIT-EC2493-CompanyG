package com.sliit.companyg.feedback.repository;

import java.sql.SQLException;

/**
 * Persistence contract for academic modules.
 */
public interface ModuleRepository {

    /**
     * Deletes a module by primary key.
     *
     * @param moduleId module identifier
     * @throws SQLException if the database rejects the deletion
     */
    void deleteById(Long moduleId) throws SQLException;
}
