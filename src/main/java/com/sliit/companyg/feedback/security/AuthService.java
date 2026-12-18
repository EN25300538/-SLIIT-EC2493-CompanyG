package com.sliit.companyg.feedback.security;

import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;


@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final AuditLogRepository auditLogRepository;

    public AuthService(
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            AuditLogRepository auditLogRepository) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher must not be null");
        this.auditLogRepository = Objects.requireNonNull(auditLogRepository, "auditLogRepository must not be null");
    }


    public Optional<User> login(String username, String plainPassword) {
        if (username == null || username.isBlank() || plainPassword == null || plainPassword.isEmpty()) {
            return Optional.empty();
        }
        Optional<User> candidate = userRepository.findByUsername(username.trim());
        if (candidate.isEmpty()) {
            return Optional.empty();
        }
        User user = candidate.get();
        if (!user.isActive()) {
            return Optional.empty();
        }
        if (!passwordHasher.verify(plainPassword, user.getSalt(), user.getPasswordHash())) {
            return Optional.empty();
        }
        auditLogRepository.save(AuditLog.record(user, null, "LOGIN", "Staff user authenticated"));
        return Optional.of(user);
    }


    public User authenticate(String username, String plainPassword) {
        return login(username, plainPassword)
                .orElseThrow(() -> new SecurityException("Invalid username or password"));
    }


    public void requireRole(User user, UserRole... allowedRoles) {
        if (user == null || !user.isActive()) {
            throw new SecurityException("Authentication required");
        }
        if (allowedRoles == null || allowedRoles.length == 0) {
            return;
        }
        boolean authorized = Arrays.stream(allowedRoles).anyMatch(r -> r == user.getRole());
        if (!authorized) {
            throw new SecurityException("Access denied for role: " + user.getRole());
        }
    }

    
    public void requireCanViewLecturerReport(User user, Long targetLecturerId) {
        if (user == null || !user.isActive() || !user.canViewLecturerReport(targetLecturerId)) {
            throw new SecurityException("User is not authorized to view reports for lecturer " + targetLecturerId);
        }
    }
}
