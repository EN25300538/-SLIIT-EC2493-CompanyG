package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.Question;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for feedback form {@link Question} definitions.
 */
public interface QuestionRepository {

    /**
     * Finds a question by its primary key.
     *
     * @param id question identifier
     * @return matching question if found
     */
    Optional<Question> findById(Long id);

    /**
     * Returns all questions ordered by {@code displayOrder}.
     *
     * @return list of all questions
     */
    List<Question> findAll();

    /**
     * Returns all active questions ordered by {@code displayOrder}.
     *
     * @return list of active questions
     */
    List<Question> findActive();

    /**
     * Returns all questions assigned to the given session, ordered by session display order.
     *
     * @param sessionId feedback session identifier
     * @return ordered list of questions for the session
     */
    List<Question> findBySessionId(Long sessionId);

    /**
     * Inserts a new question or updates an existing one.
     *
     * @param question question to persist
     * @return persisted question with assigned ID
     */
    Question save(Question question);

    /**
     * Soft-deactivates a question so historical responses remain intact.
     *
     * @param id question identifier
     */
    void deactivate(Long id);

    /**
     * Links an existing question to a feedback session with the specified display order.
     *
     * @param sessionId    target feedback session ID
     * @param questionId   target question ID
     * @param displayOrder display position within the session
     */
    void assignToSession(Long sessionId, Long questionId, int displayOrder);
}
