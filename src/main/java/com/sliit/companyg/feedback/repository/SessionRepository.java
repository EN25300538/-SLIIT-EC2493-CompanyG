package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.SessionStatus;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for {@link FeedbackSession} records.
 */
public interface SessionRepository {

    /**
     * Finds a feedback session by primary key, including its module, lecturer,
     * semester, and assigned questions.
     *
     * @param id session identifier
     * @return matching session if found
     */
    Optional<FeedbackSession> findById(Long id);

    /**
     * Finds a feedback session by its unique QR access token.
     *
     * @param qrToken unique QR token string
     * @return matching session if found
     */
    Optional<FeedbackSession> findByQrToken(String qrToken);

    /**
     * Returns all feedback sessions ordered by open date descending.
     *
     * @return list of all sessions
     */
    List<FeedbackSession> findAll();

    /**
     * Returns all feedback sessions matching the given lifecycle status.
     *
     * @param status target {@link SessionStatus}
     * @return matching sessions
     */
    List<FeedbackSession> findByStatus(SessionStatus status);

    /**
     * Inserts a new feedback session or updates an existing one.
     *
     * @param session session to persist
     * @return persisted session with assigned ID
     */
    FeedbackSession save(FeedbackSession session);

    /**
     * Updates the lifecycle status of a feedback session.
     *
     * @param sessionId session identifier
     * @param status    new status
     */
    void updateStatus(Long sessionId, SessionStatus status);

    /**
     * Deletes a feedback session and any dependent child records.
     *
     * @param sessionId session identifier
     */
    void deleteById(int sessionId);
}
