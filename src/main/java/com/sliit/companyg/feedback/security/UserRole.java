package com.sliit.companyg.feedback.security;

/**
 * Staff roles supported by the feedback system.
 * Students do not have user accounts and never log in.
 */
public enum UserRole {
    /** System administrator managing modules, sessions, questions, and access codes. */
    ADMIN,
    /** Faculty Dean reviewing and approving or rejecting generated reports. */
    DEAN,
    /** Lecturer in Charge with read-only access to their own approved reports. */
    LIC
}
