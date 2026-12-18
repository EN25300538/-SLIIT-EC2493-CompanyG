package com.sliit.companyg.feedback.security;

/**
 * Lecturer in Charge (LIC) user with read-only access to their own approved reports.
 */
public class LecturerInCharge extends User {

    private Long lecturerId;

    public LecturerInCharge(
            Long id,
            String username,
            String passwordHash,
            String salt,
            String fullName,
            String email,
            Long lecturerId,
            boolean active) {
        super(id, username, passwordHash, salt, fullName, email, active);
        setLecturerId(lecturerId);
    }

    public Long getLecturerId() {
        return lecturerId;
    }

    public final void setLecturerId(Long lecturerId) {
        if (lecturerId == null || lecturerId <= 0) {
            throw new IllegalArgumentException("lecturerId must be positive for LecturerInCharge");
        }
        this.lecturerId = lecturerId;
    }

    @Override
    public UserRole getRole() {
        return UserRole.LIC;
    }

    @Override
    public boolean canViewLecturerReport(Long targetLecturerId) {
        return targetLecturerId != null && targetLecturerId.equals(this.lecturerId);
    }
}
