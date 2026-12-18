package com.sliit.companyg.feedback.web;

import com.sliit.companyg.feedback.approval.ApprovalService;
import com.sliit.companyg.feedback.domain.exception.ReportNotApprovedException;
import com.sliit.companyg.feedback.security.User;
import com.sliit.companyg.feedback.security.UserRole;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Shows the Dean's rejection reasons and lets an Administrator regenerate a report. */
@Controller
public class ReportResubmissionController {
    private static final Logger log = LoggerFactory.getLogger(ReportResubmissionController.class);
    private final ApprovalService approvalService;

    public ReportResubmissionController(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    /** Lists reports that need a new review. */
    @GetMapping("/admin/reports/rejected")
    public String showRejectedReports(HttpSession session, Model model) {
        User admin = currentAdmin(session);
        if (admin == null) return "redirect:/login";
        model.addAttribute("reports", approvalService.getRejectedReports(admin));
        return "rejectedReports";
    }

    /** Generates a new pending PDF after an Administrator reviews the rejection. */
    @PostMapping("/admin/reports/{id}/resubmit")
    public String resubmit(@PathVariable Long id, HttpSession session, RedirectAttributes flash) {
        User admin = currentAdmin(session);
        if (admin == null) return "redirect:/login";
        try {
            approvalService.resubmitRejectedReport(id, admin);
            flash.addFlashAttribute("message", "Report regenerated and sent to the Dean for review.");
        } catch (ReportNotApprovedException ex) {
            flash.addFlashAttribute("error", "This report is no longer awaiting correction.");
        } catch (RuntimeException ex) {
            log.warn("Resubmission failed for report {}", id, ex);
            flash.addFlashAttribute("error", "The report could not be regenerated. See the server log.");
        }
        return "redirect:/admin/reports/rejected";
    }

    private User currentAdmin(HttpSession session) {
        User user = (User) session.getAttribute(LoginController.SESSION_USER_KEY);
        return user != null && user.isActive() && user.getRole() == UserRole.ADMIN ? user : null;
    }
}
