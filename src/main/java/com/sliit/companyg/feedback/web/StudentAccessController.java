package com.sliit.companyg.feedback.web;

import com.sliit.companyg.feedback.anonymity.AccessCodeService;
import com.sliit.companyg.feedback.domain.AccessCode;
import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.QuestionType;
import com.sliit.companyg.feedback.domain.exception.DuplicateSubmissionException;
import com.sliit.companyg.feedback.domain.exception.InvalidAccessCodeException;
import com.sliit.companyg.feedback.repository.AccessCodeRepository;
import com.sliit.companyg.feedback.repository.SessionRepository;
import com.sliit.companyg.feedback.submission.FeedbackSubmissionService;
import com.sliit.companyg.feedback.submission.SubmissionConfirmation;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Handles anonymous student access-code validation, dynamic form rendering,
 * and anonymous feedback submission (FR1–FR6).
 */
@Controller
public class StudentAccessController {

    private final AccessCodeRepository accessCodeRepository;
    private final AccessCodeService accessCodeService;
    private final SessionRepository sessionRepository;
    private final FeedbackSubmissionService submissionService;

    public StudentAccessController(
            AccessCodeRepository accessCodeRepository,
            AccessCodeService accessCodeService,
            SessionRepository sessionRepository,
            FeedbackSubmissionService submissionService) {
        this.accessCodeRepository = Objects.requireNonNull(accessCodeRepository, "accessCodeRepository must not be null");
        this.accessCodeService = Objects.requireNonNull(accessCodeService, "accessCodeService must not be null");
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
        this.submissionService = Objects.requireNonNull(submissionService, "submissionService must not be null");
    }

    @GetMapping("/student/code")
    public String showCodeForm(@RequestParam(required = false) String qrToken, Model model) {
        if (qrToken != null && !qrToken.isBlank()) {
            sessionRepository.findByQrToken(qrToken)
                    .ifPresent(s -> model.addAttribute("sessionTitle", s.getModule().getCode() + " - " + s.getTitle()));
        }
        return "studentCode";
    }

    @GetMapping("/student/session/{qrToken}")
    public String showCodeFormForQr(@PathVariable String qrToken, Model model) {
        return showCodeForm(qrToken, model);
    }

    @PostMapping("/student/code")
    public String submitCode(@RequestParam String accessCode, Model model) {
        try {
            String normalized = accessCode == null ? "" : accessCode.trim().toUpperCase();
            AccessCode found = accessCodeRepository.findByCode(normalized)
                    .orElseThrow(() -> new InvalidAccessCodeException("Invalid or unrecognized access code."));

            accessCodeService.validateCode(found.getSessionId(), normalized);

            FeedbackSession session = sessionRepository.findById(found.getSessionId())
                    .orElseThrow(() -> new InvalidAccessCodeException("Feedback session not found."));

            if (!session.isAcceptingSubmissions(LocalDate.now())) {
                model.addAttribute("error", "This feedback session is not currently open for submissions.");
                return "studentCode";
            }

            model.addAttribute("accessCode", normalized);
            model.addAttribute("feedbackSession", session);
            return "feedbackForm";
        } catch (InvalidAccessCodeException | DuplicateSubmissionException ex) {
            model.addAttribute("error", ex.getMessage());
            return "studentCode";
        }
    }

    @PostMapping("/student/submit")
    public String submitFeedback(
            @RequestParam Long sessionId,
            @RequestParam String accessCode,
            @RequestParam Map<String, String> allParams,
            Model model) {
        FeedbackSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Feedback session not found: " + sessionId));

        try {
            List<Answer> answers = extractAnswers(session.getQuestions(), allParams);
            SubmissionConfirmation confirmation = submissionService.submitFeedback(sessionId, accessCode, answers);
            model.addAttribute("confirmation", confirmation);
            return "confirmation";
        } catch (InvalidAccessCodeException | DuplicateSubmissionException
                 | IllegalArgumentException | IllegalStateException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("accessCode", accessCode);
            model.addAttribute("feedbackSession", session);
            return "feedbackForm";
        }
    }

    private List<Answer> extractAnswers(List<Question> questions, Map<String, String> params) {
        List<Answer> answers = new ArrayList<>();
        for (Question q : questions) {
            if (!q.isActive() || q.getId() == null) {
                continue;
            }
            String raw = params.get("q_" + q.getId());
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String trimmed = raw.trim();
            if (q.getQuestionType() == QuestionType.RATING) {
                answers.add(Answer.ofRating(q.getId(), Integer.parseInt(trimmed)));
            } else if (q.getQuestionType() == QuestionType.MULTIPLE_CHOICE) {
                answers.add(Answer.ofMultipleChoice(q.getId(), trimmed));
            } else {
                answers.add(Answer.ofText(q.getId(), trimmed));
            }
        }
        return answers;
    }
}
