package com.sliit.companyg.feedback.repository;

import java.sql.SQLException;

/**
 * Persistence contract for lecturers in charge.
 */
public interface LecturerRepository {

    /**
     * Deletes a lecturer by primary key.
     *
     * @param lecturerId lecturer identifier
     * @throws SQLException if the database rejects the deletion
     */
    void deleteById(Long lecturerId) throws SQLException;
}
