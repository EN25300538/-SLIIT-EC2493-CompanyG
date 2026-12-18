package com.sliit.companyg.feedback.domain;

import java.util.regex.Pattern;

/**
 * Lecturer in Charge (LIC) of one or more modules who receives approved feedback reports.
 */
public class Lecturer {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private Long id;
    private String staffId;
    private String fullName;
    private String email;
    private String department;
    private boolean active;

    /**
     * Constructs a lecturer with validated identity and email address.
     *
     * @param id         database identifier (null before persistence)
     * @param staffId    institutional staff identifier
     * @param fullName   lecturer full name including title
     * @param email      institutional email used for report delivery
     * @param department academic department
     * @param active     whether the lecturer is active
     */
    public Lecturer(Long id, String staffId, String fullName, String email, String department, boolean active) {
        this.id = id;
        setStaffId(staffId);
        setFullName(fullName);
        setEmail(email);
        setDepartment(department);
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Lecturer id must be positive");
        }
        this.id = id;
    }

    public String getStaffId() {
        return staffId;
    }

    public final void setStaffId(String staffId) {
        if (staffId == null || staffId.isBlank()) {
            throw new IllegalArgumentException("staffId must not be blank");
        }
        this.staffId = staffId.trim();
    }

    public String getFullName() {
        return fullName;
    }

    public final void setFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("fullName must not be blank");
        }
        this.fullName = fullName.trim();
    }

    public String getEmail() {
        return email;
    }

    public final void setEmail(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("Invalid lecturer email address: " + email);
        }
        this.email = email.trim().toLowerCase();
    }

    public String getDepartment() {
        return department;
    }

    public final void setDepartment(String department) {
        if (department == null || department.isBlank()) {
            throw new IllegalArgumentException("department must not be blank");
        }
        this.department = department.trim();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
