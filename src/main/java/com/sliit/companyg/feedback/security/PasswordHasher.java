package com.sliit.companyg.feedback.security;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Cryptographic password hashing utility using per-user random salts and
 * iterated SHA-256 digests. Plain-text passwords are never stored or returned.
 */
@Component
public class PasswordHasher {

    private static final int SALT_BYTES = 16;
    private static final int HASH_ITERATIONS = 10_000;
    private static final String ALGORITHM = "SHA-256";

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a cryptographically random Base64-encoded salt.
     *
     * @return random salt string
     */
    public String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        secureRandom.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /**
     * Computes a salted, stretched SHA-256 hash of {@code plainPassword}.
     *
     * @param plainPassword candidate raw password (non-null, non-empty)
     * @param salt          Base64-encoded salt
     * @return Base64-encoded password hash
     */
    public String hash(String plainPassword, String salt) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException("Password must not be empty");
        }
        if (salt == null || salt.isBlank()) {
            throw new IllegalArgumentException("Salt must not be blank");
        }

        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            byte[] saltBytes = salt.trim().getBytes(StandardCharsets.UTF_8);
            byte[] passwordBytes = plainPassword.getBytes(StandardCharsets.UTF_8);

            digest.update(saltBytes);
            byte[] hashed = digest.digest(passwordBytes);

            for (int i = 1; i < HASH_ITERATIONS; i++) {
                digest.reset();
                digest.update(saltBytes);
                hashed = digest.digest(hashed);
            }
            return Base64.getEncoder().encodeToString(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    /**
     * Verifies a candidate plain-text password against a stored salt and hash
     * using constant-time comparison.
     *
     * @param plainPassword candidate raw password
     * @param salt          stored per-user salt
     * @param expectedHash  stored password hash
     * @return true if the password matches
     */
    public boolean verify(String plainPassword, String salt, String expectedHash) {
        if (plainPassword == null || plainPassword.isEmpty()
                || salt == null || salt.isBlank()
                || expectedHash == null || expectedHash.isBlank()) {
            return false;
        }
        String computed = hash(plainPassword, salt);
        return MessageDigest.isEqual(
                computed.getBytes(StandardCharsets.UTF_8),
                expectedHash.trim().getBytes(StandardCharsets.UTF_8));
    }
}
