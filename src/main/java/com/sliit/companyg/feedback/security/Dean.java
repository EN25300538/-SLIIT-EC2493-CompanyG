package com.sliit.companyg.feedback.security;

/**
 * Dean of the Faculty of Engineering who reviews pending feedback reports
 * and approves or rejects them before email delivery to the LIC.
 */
public class Dean extends User {

    public Dean(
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
        return UserRole.DEAN;
    }

    @Override
    public boolean canApproveReports() {
        return true;
    }

    @Override
    public boolean canViewLecturerReport(Long targetLecturerId) {
        return true;
    }
}
