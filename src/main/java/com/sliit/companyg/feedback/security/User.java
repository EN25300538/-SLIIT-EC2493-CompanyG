package com.sliit.companyg.feedback.security;

import java.util.regex.Pattern;

/**
 * Abstract base class for authenticated staff users ({@link Administrator}, {@link Dean},
 * and {@link LecturerInCharge}). Students do not log in and are never modeled as users.
 */
public abstract class User {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private Long id;
    private String username;
    private String passwordHash;
    private String salt;
    private String fullName;
    private String email;
    private boolean active;

    /**
     * Constructs a staff user with validated identity and salted password hash.
     *
     * @param id           database identifier (null before persistence)
     * @param username     unique login username
     * @param passwordHash salted hash of the user's password (never plain text)
     * @param salt         per-user cryptographic salt
     * @param fullName     user's display name
     * @param email        institutional email address
     * @param active       whether the account is enabled
     */
    protected User(
            Long id,
            String username,
            String passwordHash,
            String salt,
            String fullName,
            String email,
            boolean active) {
        this.id = id;
        setUsername(username);
        setPasswordHash(passwordHash);
        setSalt(salt);
        setFullName(fullName);
        setEmail(email);
        this.active = active;
    }

    /**
     * Returns the staff role associated with this user subtype.
     *
     * @return {@link UserRole}
     */
    public abstract UserRole getRole();

    /**
     * Returns true if this user is permitted to administer modules, sessions, and questions.
     *
     * @return true for administrators
     */
    public boolean canManageFeedbackSetup() {
        return false;
    }

    /**
     * Returns true if this user is permitted to approve or reject feedback reports.
     *
     * @return true for the Dean
     */
    public boolean canApproveReports() {
        return false;
    }

    /**
     * Returns true if this user may view an approved report belonging to {@code targetLecturerId}.
     *
     * @param targetLecturerId lecturer ID owning the report
     * @return true if authorized
     */
    public boolean canViewLecturerReport(Long targetLecturerId) {
        return false;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("User id must be positive");
        }
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public final void setUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username must not be blank");
        }
        this.username = username.trim().toLowerCase();
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public final void setPasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("passwordHash must not be blank");
        }
        this.passwordHash = passwordHash.trim();
    }

    public String getSalt() {
        return salt;
    }

    public final void setSalt(String salt) {
        if (salt == null || salt.isBlank()) {
            throw new IllegalArgumentException("salt must not be blank");
        }
        this.salt = salt.trim();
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
            throw new IllegalArgumentException("Invalid user email: " + email);
        }
        this.email = email.trim().toLowerCase();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
