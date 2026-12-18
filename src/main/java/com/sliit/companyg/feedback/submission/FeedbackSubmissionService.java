package com.sliit.companyg.feedback.submission;

import com.sliit.companyg.feedback.anonymity.AccessCodeService;
import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.Response;
import com.sliit.companyg.feedback.repository.ResponseRepository;
import com.sliit.companyg.feedback.repository.SessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles anonymous student feedback submission.
 * Validates mandatory and optional answers against the session's question set,
 * enforces single submission per access code via {@link AccessCodeService},
 * persists the {@link Response} with no identity metadata, and returns an
 * anonymous {@link SubmissionConfirmation}.
 */
@Service
public class FeedbackSubmissionService {

    private final SessionRepository sessionRepository;
    private final AccessCodeService accessCodeService;
    private final ResponseRepository responseRepository;

    public FeedbackSubmissionService(
            SessionRepository sessionRepository,
            AccessCodeService accessCodeService,
            ResponseRepository responseRepository) {
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
        this.accessCodeService = Objects.requireNonNull(accessCodeService, "accessCodeService must not be null");
        this.responseRepository = Objects.requireNonNull(responseRepository, "responseRepository must not be null");
    }

    /**
     * Submits anonymous feedback for {@code sessionId} using the current date.
     *
     * @param sessionId  target feedback session ID
     * @param accessCode single-use access code
     * @param answers    submitted answers
     * @return anonymous {@link SubmissionConfirmation}
     */
    @Transactional
    public SubmissionConfirmation submitFeedback(Long sessionId, String accessCode, List<Answer> answers) {
        return submitFeedback(sessionId, accessCode, answers, LocalDate.now());
    }

    /**
     * Submits anonymous feedback for {@code sessionId} on {@code submissionDate}.
     *
     * @param sessionId      target feedback session ID
     * @param accessCode     single-use access code
     * @param answers        submitted answers
     * @param submissionDate date-only submission date (never a precise timestamp)
     * @return anonymous {@link SubmissionConfirmation}
     */
    @Transactional
    public SubmissionConfirmation submitFeedback(
            Long sessionId,
            String accessCode,
            List<Answer> answers,
            LocalDate submissionDate) {
        if (sessionId == null || sessionId <= 0) {
            throw new IllegalArgumentException("sessionId must be positive");
        }
        LocalDate effectiveDate = submissionDate == null ? LocalDate.now() : submissionDate;

        FeedbackSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Feedback session not found: " + sessionId));

        if (!session.isAcceptingSubmissions(effectiveDate)) {
            throw new IllegalStateException("Feedback session '" + session.getTitle() + "' is not currently open");
        }

        // Validate code eligibility and all answers before redeeming the code.
        accessCodeService.validateCode(sessionId, accessCode);
        List<Answer> validatedAnswers = validateAnswers(session.getQuestions(), answers);

        // Redeem code atomically in access_codes (zero link to responses).
        accessCodeService.redeemCode(sessionId, accessCode);

        // Persist anonymous response with random UUID and date-only field.
        Response anonymousResponse = Response.of(
                UUID.randomUUID().toString(),
                sessionId,
                effectiveDate,
                validatedAnswers);
        responseRepository.save(anonymousResponse);

        return new SubmissionConfirmation(
                "Thank you. Your anonymous feedback has been recorded.",
                session.getModule().getCode(),
                session.getModule().getName(),
                session.getTitle(),
                effectiveDate);
    }

    private List<Answer> validateAnswers(List<Question> questions, List<Answer> answers) {
        if (questions == null || questions.isEmpty()) {
            throw new IllegalStateException("Feedback session has no configured questions");
        }

        Map<Long, Question> questionMap = new LinkedHashMap<>();
        for (Question q : questions) {
            if (q.isActive() && q.getId() != null) {
                questionMap.put(q.getId(), q);
            }
        }

        Map<Long, Answer> providedByQuestion = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();

        if (answers != null) {
            for (Answer answer : answers) {
                if (answer == null) {
                    continue;
                }
                Long qId = answer.getQuestionId();
                if (!questionMap.containsKey(qId)) {
                    errors.add("Answer references unknown or inactive question ID " + qId);
                    continue;
                }
                if (providedByQuestion.containsKey(qId)) {
                    errors.add("Duplicate answer provided for question ID " + qId);
                    continue;
                }
                providedByQuestion.put(qId, answer);
            }
        }

        List<Answer> acceptedAnswers = new ArrayList<>();
        for (Question question : questionMap.values()) {
            Answer answer = providedByQuestion.get(question.getId());
            boolean missingOrEmpty = answer == null || answer.isEmpty();

            if (question.isMandatory() && missingOrEmpty) {
                errors.add("Mandatory question is unanswered: " + question.getQuestionText());
                continue;
            }
            if (!missingOrEmpty) {
                if (!question.isValidAnswer(answer)) {
                    errors.add("Invalid answer for question: " + question.getQuestionText());
                } else {
                    acceptedAnswers.add(answer);
                }
            }
        }

        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", errors));
        }
        if (acceptedAnswers.isEmpty()) {
            throw new IllegalArgumentException("At least one valid answer must be submitted");
        }
        return acceptedAnswers;
    }
}
