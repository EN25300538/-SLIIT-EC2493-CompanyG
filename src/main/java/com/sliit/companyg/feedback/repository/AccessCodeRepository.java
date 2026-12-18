package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.AccessCode;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for single-use {@link AccessCode} tokens.
 * Kept strictly isolated from {@link ResponseRepository} per Section 8 Anonymity Design.
 */
public interface AccessCodeRepository {

    /**
     * Persists a single access code.
     *
     * @param accessCode access code to store
     * @return persisted access code with generated ID
     */
    AccessCode save(AccessCode accessCode);

    /**
     * Persists a batch of access codes atomically.
     *
     * @param accessCodes list of access codes to insert
     * @return persisted access codes with generated IDs
     */
    List<AccessCode> saveAll(List<AccessCode> accessCodes);

    /**
     * Finds an access code record by its token string.
     *
     * @param code unique token string
     * @return matching access code if found
     */
    Optional<AccessCode> findByCode(String code);

    /**
     * Returns all access codes belonging to a session.
     *
     * @param sessionId feedback session identifier
     * @return list of access codes
     */
    List<AccessCode> findBySessionId(Long sessionId);

    /**
     * Atomically marks an access code as used if and only if it belongs to
     * {@code sessionId} and is currently unused.
     *
     * @param sessionId feedback session identifier
     * @param code      token string
     * @return true if the code existed, belonged to the session, and was transitioned from unused to used
     */
    boolean markUsedIfUnused(Long sessionId, String code);

    /**
     * Counts remaining unused access codes for a session.
     *
     * @param sessionId feedback session identifier
     * @return count of unused codes
     */
    int countUnusedBySessionId(Long sessionId);
}
