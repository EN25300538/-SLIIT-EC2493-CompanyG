package com.sliit.companyg.feedback.security;

/**
 * Faculty Administrator user who configures modules, lecturers, semesters,
 * feedback sessions, questions, and access codes.
 */
public class Administrator extends User {

    public Administrator(
            Long id,
            String username,
            String passwordHash,
            String salt,
            String fullName,
            String email,
            boolean active) {
        super(id, username, passwordHash, salt, fullName, email, active);
    }

    @Override
    public UserRole getRole() {
        return UserRole.ADMIN;
    }

    @Override
    public boolean canManageFeedbackSetup() {
        return true;
    }

    @Override
    public boolean canViewLecturerReport(Long targetLecturerId) {
        return true;
    }
}
