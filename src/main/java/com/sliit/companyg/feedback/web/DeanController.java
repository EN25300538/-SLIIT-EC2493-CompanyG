package com.sliit.companyg.feedback.web;

import com.sliit.companyg.feedback.approval.ApprovalService;
import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.exception.EmailDeliveryException;
import com.sliit.companyg.feedback.repository.SessionRepository;
import com.sliit.companyg.feedback.security.AuthService;
import com.sliit.companyg.feedback.security.User;
import com.sliit.companyg.feedback.security.UserRole;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Dean report review portal supporting checkbox approval and rejection with comments (FR16–FR18).
 */
@Controller
public class DeanController {

    public record PendingReportView(Long id, String moduleCode, String semester, String fileName, String status) {
    }

    private final ApprovalService approvalService;
    private final SessionRepository sessionRepository;
    private final AuthService authService;

    public DeanController(
            ApprovalService approvalService,
            SessionRepository sessionRepository,
            AuthService authService) {
        this.approvalService = Objects.requireNonNull(approvalService, "approvalService must not be null");
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
        this.authService = Objects.requireNonNull(authService, "authService must not be null");
    }

    @GetMapping("/dean/review")
    public String showReviewPortal(HttpSession httpSession, Model model) {
        User dean = getAuthenticatedDean(httpSession);
        if (dean == null) {
            return "redirect:/login";
        }
        List<Report> pending = approvalService.getPendingReports();
        List<PendingReportView> views = new ArrayList<>(pending.size());
        for (Report report : pending) {
            FeedbackSession session = sessionRepository.findById(report.getSessionId()).orElse(null);
            String moduleCode = session != null ? session.getModule().getCode() : "Session #" + report.getSessionId();
            String semester = session != null ? session.getSemester().getCode() : "-";
            views.add(new PendingReportView(
                    report.getId(), moduleCode, semester, report.getFileName(), report.getStatus().name()));
        }
        model.addAttribute("reports", views);
        return "deanReview";
    }

    @PostMapping("/dean/review")
    public String processDecisions(
            @RequestParam(required = false) List<Long> approve,
            @RequestParam Map<String, String> allParams,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        User dean = getAuthenticatedDean(httpSession);
        if (dean == null) {
            return "redirect:/login";
        }

        int approvedCount = 0;
        int rejectedCount = 0;
        List<String> warnings = new ArrayList<>();

        for (Report report : approvalService.getPendingReports()) {
            Long id = report.getId();
            boolean checked = approve != null && approve.contains(id);
            String comment = allParams.get("comment_" + id);

            if (checked) {
                try {
                    approvalService.approveReport(id, dean, "Approved by Dean");
                    approvedCount++;
                } catch (EmailDeliveryException ex) {
                    approvedCount++;
                    warnings.add("Report #" + id + " approved, but email delivery failed: " + ex.getMessage());
                }
            } else if (comment != null && !comment.isBlank()) {
                approvalService.rejectReport(id, dean, comment);
                rejectedCount++;
            }
        }

        if (approvedCount > 0 || rejectedCount > 0) {
            redirectAttributes.addFlashAttribute("message",
                    String.format("Processed %d approval(s) and %d rejection(s).", approvedCount, rejectedCount));
        }
        if (!warnings.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", String.join(" ", warnings));
        }
        return "redirect:/dean/review";
    }

    private User getAuthenticatedDean(HttpSession httpSession) {
        User user = (User) httpSession.getAttribute(LoginController.SESSION_USER_KEY);
        if (user == null) {
            return null;
        }
        authService.requireRole(user, UserRole.DEAN);
        return user;
    }
}
