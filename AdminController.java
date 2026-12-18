package com.sliit.companyg.feedback.web;

import com.sliit.companyg.feedback.anonymity.AccessCodeService;
import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.approval.ReportRepository;
import com.sliit.companyg.feedback.domain.AccessCode;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.Lecturer;
import com.sliit.companyg.feedback.domain.Module;
import com.sliit.companyg.feedback.domain.MultipleChoiceQuestion;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.QuestionType;
import com.sliit.companyg.feedback.domain.RatingQuestion;
import com.sliit.companyg.feedback.domain.Semester;
import com.sliit.companyg.feedback.domain.SessionStatus;
import com.sliit.companyg.feedback.domain.TextQuestion;
import com.sliit.companyg.feedback.repository.LecturerRepository;
import com.sliit.companyg.feedback.repository.ModuleRepository;
import com.sliit.companyg.feedback.repository.QuestionRepository;
import com.sliit.companyg.feedback.repository.SessionRepository;
import com.sliit.companyg.feedback.scheduler.SessionScheduler;
import com.sliit.companyg.feedback.security.AuthService;
import com.sliit.companyg.feedback.security.User;
import com.sliit.companyg.feedback.security.UserRole;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Administrator portal for managing modules, LICs, semesters, feedback sessions,
 * questions, access code batches, and email delivery monitoring (FR7–FR10, FR22).
 */
@Controller
public class AdminController {

    private final JdbcTemplate jdbcTemplate;
    private final ModuleRepository moduleRepository;
    private final LecturerRepository lecturerRepository;
    private final SessionRepository sessionRepository;
    private final QuestionRepository questionRepository;
    private final ReportRepository reportRepository;
    private final AccessCodeService accessCodeService;
    private final SessionScheduler sessionScheduler;
    private final AuthService authService;

    public AdminController(
            JdbcTemplate jdbcTemplate,
            ModuleRepository moduleRepository,
            LecturerRepository lecturerRepository,
            SessionRepository sessionRepository,
            QuestionRepository questionRepository,
            ReportRepository reportRepository,
            AccessCodeService accessCodeService,
            SessionScheduler sessionScheduler,
            AuthService authService) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
        this.moduleRepository = Objects.requireNonNull(moduleRepository, "moduleRepository must not be null");
        this.lecturerRepository = Objects.requireNonNull(lecturerRepository, "lecturerRepository must not be null");
        this.sessionRepository = Objects.requireNonNull(sessionRepository, "sessionRepository must not be null");
        this.questionRepository = Objects.requireNonNull(questionRepository, "questionRepository must not be null");
        this.reportRepository = Objects.requireNonNull(reportRepository, "reportRepository must not be null");
        this.accessCodeService = Objects.requireNonNull(accessCodeService, "accessCodeService must not be null");
        this.sessionScheduler = Objects.requireNonNull(sessionScheduler, "sessionScheduler must not be null");
        this.authService = Objects.requireNonNull(authService, "authService must not be null");
    }

    @GetMapping("/admin/panel")
    public String showAdminPanel(HttpSession httpSession, Model model) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        model.addAttribute("modules", findAllModules());
        model.addAttribute("lecturers", findAllLecturers());
        model.addAttribute("semesters", findAllSemesters());
        model.addAttribute("sessions", sessionRepository.findAll());
        model.addAttribute("questions", questionRepository.findAll());
        model.addAttribute("reports", reportRepository.findAll());
        return "adminPanel";
    }

    @PostMapping("/admin/modules")
    public String createModule(
            @RequestParam String code,
            @RequestParam String name,
            @RequestParam int level,
            @RequestParam String department,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        Module module = new Module(null, code, name, level, department, true);
        jdbcTemplate.update(
                "INSERT INTO modules (code, name, level, department, active) VALUES (?, ?, ?, ?, 1)",
                module.getCode(), module.getName(), module.getLevel(), module.getDepartment());
        redirectAttributes.addFlashAttribute("message", "Added module " + module.getCode());
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/lecturers")
    public String createLecturer(
            @RequestParam String staffId,
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String department,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        Lecturer lic = new Lecturer(null, staffId, fullName, email, department, true);
        jdbcTemplate.update(
                "INSERT INTO lecturers (staff_id, full_name, email, department, active) VALUES (?, ?, ?, ?, 1)",
                lic.getStaffId(), lic.getFullName(), lic.getEmail(), lic.getDepartment());
        redirectAttributes.addFlashAttribute("message", "Added lecturer " + lic.getFullName());
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/modules/{id}/delete")
    public String deleteModule(
            @PathVariable Long id,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        try {
            moduleRepository.deleteById(id);
            redirectAttributes.addFlashAttribute("message", "Deleted module #" + id);
        } catch (DataIntegrityViolationException | UncategorizedSQLException | SQLException ex) {
            redirectAttributes.addFlashAttribute("error",
                    "Cannot delete this module because it is referenced by a feedback session.");
        }
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/lecturers/{id}/delete")
    public String deleteLecturer(
            @PathVariable Long id,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        try {
            lecturerRepository.deleteById(id);
            redirectAttributes.addFlashAttribute("message", "Deleted lecturer #" + id);
        } catch (DataIntegrityViolationException | UncategorizedSQLException | SQLException ex) {
            redirectAttributes.addFlashAttribute("error",
                    "Cannot delete this lecturer because they are referenced by a feedback session.");
        }
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/semesters")
    public String createSemester(
            @RequestParam String code,
            @RequestParam String name,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        Semester semester = new Semester(null, code, name, startDate, endDate, true);
        jdbcTemplate.update(
                "INSERT INTO semesters (code, name, start_date, end_date, active) VALUES (?, ?, ?, ?, 1)",
                semester.getCode(), semester.getName(),
                semester.getStartDate().toString(), semester.getEndDate().toString());
        redirectAttributes.addFlashAttribute("message", "Added semester " + semester.getCode());
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/sessions")
    public String createSession(
            @RequestParam Long moduleId,
            @RequestParam Long lecturerId,
            @RequestParam Long semesterId,
            @RequestParam String title,
            @RequestParam LocalDate openDate,
            @RequestParam LocalDate closeDate,
            @RequestParam int enrolmentCount,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        Module module = findModuleById(moduleId);
        Lecturer lecturer = findLecturerById(lecturerId);
        Semester semester = findSemesterById(semesterId);
        List<Question> activeQuestions = questionRepository.findActive();

        String qrToken = "QR-" + module.getCode() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDate today = LocalDate.now();
        SessionStatus initialStatus = (!today.isBefore(openDate) && !today.isAfter(closeDate))
                ? SessionStatus.OPEN : SessionStatus.SCHEDULED;

        FeedbackSession session = new FeedbackSession(
                null, module, lecturer, semester, title,
                openDate, closeDate, enrolmentCount, initialStatus, qrToken, activeQuestions);
        sessionRepository.save(session);
        redirectAttributes.addFlashAttribute("message", "Created session '" + session.getTitle() + "'");
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/sessions/{id}/close")
    public String closeSessionManually(
            @PathVariable Long id,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        Optional<Report> report = sessionScheduler.closeAndGenerateReport(id);
        if (report.isPresent()) {
            redirectAttributes.addFlashAttribute("message",
                    "Session closed and report generated (" + report.get().getFileName() + ").");
        } else {
            redirectAttributes.addFlashAttribute("error",
                    "Session closed, but response count is below the minimum anonymity threshold.");
        }
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/sessions/{id}/delete")
    public String deleteSession(
            @PathVariable int id,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        sessionRepository.deleteById(id);
        redirectAttributes.addFlashAttribute("message", "Deleted session #" + id);
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/questions")
    public String createQuestion(
            @RequestParam String sectionName,
            @RequestParam String questionText,
            @RequestParam QuestionType questionType,
            @RequestParam(defaultValue = "false") boolean mandatory,
            @RequestParam(defaultValue = "10") int displayOrder,
            @RequestParam(required = false) String options,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        Question question = switch (questionType) {
            case RATING -> new RatingQuestion(null, sectionName, questionText, mandatory, displayOrder, true);
            case MULTIPLE_CHOICE -> {
                List<String> optList = options == null ? List.of() : Arrays.stream(options.split("\\|"))
                        .map(String::trim).filter(s -> !s.isEmpty()).toList();
                yield new MultipleChoiceQuestion(null, sectionName, questionText, mandatory, displayOrder, true, optList);
            }
            case TEXT -> new TextQuestion(null, sectionName, questionText, mandatory, displayOrder, true);
        };
        questionRepository.save(question);
        redirectAttributes.addFlashAttribute("message", "Added question to " + sectionName);
        return "redirect:/admin/panel";
    }

    @PostMapping("/admin/questions/{id}/deactivate")
    public String deactivateQuestion(
            @PathVariable Long id,
            HttpSession httpSession,
            RedirectAttributes redirectAttributes) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        questionRepository.deactivate(id);
        redirectAttributes.addFlashAttribute("message", "Deactivated question #" + id);
        return "redirect:/admin/panel";
    }

    @GetMapping("/admin/qr")
    public String showQRGenerator(HttpSession httpSession, Model model) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        List<FeedbackSession> sessions = sessionRepository.findAll();
        Map<Long, Integer> unusedCounts = new LinkedHashMap<>();
        for (FeedbackSession s : sessions) {
            unusedCounts.put(s.getId(), accessCodeService.getRemainingUnusedCount(s.getId()));
        }
        model.addAttribute("sessions", sessions);
        model.addAttribute("unusedCounts", unusedCounts);
        return "qrCodeGenerator";
    }

    @PostMapping("/admin/qr/generate")
    public String generateAccessCodes(
            @RequestParam Long sessionId,
            @RequestParam int count,
            HttpSession httpSession,
            Model model) {
        if (!requireAdmin(httpSession)) {
            return "redirect:/login";
        }
        List<AccessCode> generated = accessCodeService.generateBatch(sessionId, count);
        FeedbackSession target = sessionRepository.findById(sessionId).orElseThrow();

        List<FeedbackSession> sessions = sessionRepository.findAll();
        Map<Long, Integer> unusedCounts = new LinkedHashMap<>();
        for (FeedbackSession s : sessions) {
            unusedCounts.put(s.getId(), accessCodeService.getRemainingUnusedCount(s.getId()));
        }
        model.addAttribute("sessions", sessions);
        model.addAttribute("unusedCounts", unusedCounts);
        model.addAttribute("selectedSession", target);
        model.addAttribute("generatedCodes", generated);
        return "qrCodeGenerator";
    }

    private boolean requireAdmin(HttpSession httpSession) {
        User user = (User) httpSession.getAttribute(LoginController.SESSION_USER_KEY);
        if (user == null) {
            return false;
        }
        authService.requireRole(user, UserRole.ADMIN);
        return true;
    }

    private List<Module> findAllModules() {
        return jdbcTemplate.query(
                "SELECT id, code, name, level, department, active FROM modules ORDER BY code ASC",
                (rs, rowNum) -> new Module(
                        rs.getLong("id"), rs.getString("code"), rs.getString("name"),
                        rs.getInt("level"), rs.getString("department"), rs.getInt("active") == 1));
    }

    private List<Lecturer> findAllLecturers() {
        return jdbcTemplate.query(
                "SELECT id, staff_id, full_name, email, department, active FROM lecturers ORDER BY full_name ASC",
                (rs, rowNum) -> new Lecturer(
                        rs.getLong("id"), rs.getString("staff_id"), rs.getString("full_name"),
                        rs.getString("email"), rs.getString("department"), rs.getInt("active") == 1));
    }

    private List<Semester> findAllSemesters() {
        return jdbcTemplate.query(
                "SELECT id, code, name, start_date, end_date, active FROM semesters ORDER BY start_date DESC",
                (rs, rowNum) -> new Semester(
                        rs.getLong("id"), rs.getString("code"), rs.getString("name"),
                        LocalDate.parse(rs.getString("start_date")),
                        LocalDate.parse(rs.getString("end_date")),
                        rs.getInt("active") == 1));
    }

    private Module findModuleById(Long id) {
        return findAllModules().stream().filter(m -> id.equals(m.getId())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Module not found: " + id));
    }

    private Lecturer findLecturerById(Long id) {
        return findAllLecturers().stream().filter(l -> id.equals(l.getId())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Lecturer not found: " + id));
    }

    private Semester findSemesterById(Long id) {
        return findAllSemesters().stream().filter(s -> id.equals(s.getId())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Semester not found: " + id));
    }
}
