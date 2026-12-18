package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.Response;

import java.util.List;

/**
 * Persistence contract for anonymous {@link Response} submissions and {@link Answer} values.
 * Enforces Section 8 Anonymity Design by never storing or returning student or access-code metadata.
 */
public interface ResponseRepository {

    /**
     * Persists an anonymous response and all of its answers atomically.
     *
     * @param response immutable anonymous response
     * @return persisted response
     */
    Response save(Response response);

    /**
     * Returns all anonymous responses recorded for a session.
     *
     * @param sessionId feedback session identifier
     * @return list of responses with hydrated answers
     */
    List<Response> findBySessionId(Long sessionId);

    /**
     * Counts the number of anonymous responses recorded for a session.
     *
     * @param sessionId feedback session identifier
     * @return total response count
     */
    int countBySessionId(Long sessionId);

    /**
     * Returns all flattened answers submitted for a session for question-level analysis.
     *
     * @param sessionId feedback session identifier
     * @return list of anonymous answers
     */
    List<Answer> findAnswersBySessionId(Long sessionId);
}
