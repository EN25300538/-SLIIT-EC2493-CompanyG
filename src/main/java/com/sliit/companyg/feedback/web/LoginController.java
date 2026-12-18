package com.sliit.companyg.feedback.web;

import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.approval.ReportRepository;
import com.sliit.companyg.feedback.approval.ReportStatus;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.repository.SessionRepository;
import com.sliit.companyg.feedback.security.AuthService;
import com.sliit.companyg.feedback.security.LecturerInCharge;
import com.sliit.companyg.feedback.security.User;
import com.sliit.companyg.feedback.security.UserRole;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Objects;
import java.util.Optional;


@Controller
public class LoginController {

    public static final String SESSION_USER_KEY = "loggedInUser";

    private final AuthService authService;
    private final ReportRepository reportRepository;
    private final SessionRepository sessionRepository;

    public LoginController(
            AuthService authService,
            ReportRepository reportRepository,
            SessionRepository sessionRepository) {
        this.authService = Objects.requireNonNull(authService, "authService must not be null");
        this.reportRepository = Objects.requireNonNull(reportRepository, "reportRepository must not be null");
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
    }

    @GetMapping("/login")
    public String showLogin() {
        return "login";
    }

    @PostMapping("/login")
    public String processLogin(
            @RequestParam String username,
            @RequestParam String password,
            HttpSession httpSession,
            Model model) {
        Optional<User> authenticated = authService.login(username, password);
        if (authenticated.isEmpty()) {
            model.addAttribute("error", "Invalid username or password.");
            return "login";
        }
        User user = authenticated.get();
        httpSession.setAttribute(SESSION_USER_KEY, user);
        return switch (user.getRole()) {
            case ADMIN -> "redirect:/admin/panel";
            case DEAN -> "redirect:/dean/review";
            case LIC -> "redirect:/lic/reports";
        };
    }

    @GetMapping("/logout")
    public String logout(HttpSession httpSession) {
        httpSession.invalidate();
        return "redirect:/login";
    }

    @GetMapping("/lic/reports")
    public String showLicReports(HttpSession httpSession, Model model) {
        User user = (User) httpSession.getAttribute(SESSION_USER_KEY);
        if (user == null) {
            return "redirect:/login";
        }
        authService.requireRole(user, UserRole.LIC, UserRole.ADMIN, UserRole.DEAN);
        List<Report> approved = reportRepository.findByStatus(ReportStatus.APPROVED).stream()
                .filter(r -> {
                    if (!(user instanceof LecturerInCharge lic)) {
                        return true;
                    }
                    Optional<FeedbackSession> session = sessionRepository.findById(r.getSessionId());
                    return session.isPresent()
                            && lic.canViewLecturerReport(session.get().getLecturer().getId());
                })
                .toList();
        model.addAttribute("user", user);
        model.addAttribute("reports", approved);
        return "licReports";
    }
}
