package com.sliit.companyg.feedback.domain;

import com.sliit.companyg.feedback.domain.exception.InsufficientResponsesException;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Represents a scheduled feedback collection window tied to one {@link Module},
 * one {@link Lecturer} (LIC), and one {@link Semester}.
 */
public class FeedbackSession {

    private Long id;
    private Module module;
    private Lecturer lecturer;
    private Semester semester;
    private String title;
    private LocalDate openDate;
    private LocalDate closeDate;
    private int enrolmentCount;
    private SessionStatus status;
    private String qrToken;
    private List<Question> questions;

    /**
     * Constructs a feedback session with validated relationships, window dates, and enrolment.
     */
    public FeedbackSession(
            Long id,
            Module module,
            Lecturer lecturer,
            Semester semester,
            String title,
            LocalDate openDate,
            LocalDate closeDate,
            int enrolmentCount,
            SessionStatus status,
            String qrToken,
            List<Question> questions) {
        this.id = id;
        setModule(module);
        setLecturer(lecturer);
        setSemester(semester);
        setTitle(title);
        setWindowDates(openDate, closeDate);
        setEnrolmentCount(enrolmentCount);
        setStatus(status);
        setQrToken(qrToken);
        setQuestions(questions);
    }

    /**
     * Returns true if the session is {@link SessionStatus#OPEN} and {@code date}
     * falls within [{@code openDate}, {@code closeDate}] inclusive.
     *
     * @param date date to evaluate (non-null)
     * @return true when submissions are allowed on {@code date}
     */
    public boolean isAcceptingSubmissions(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return status == SessionStatus.OPEN
                && !date.isBefore(openDate)
                && !date.isAfter(closeDate);
    }

    /**
     * Transitions the session to {@link SessionStatus#OPEN}.
     */
    public void open() {
        this.status = SessionStatus.OPEN;
    }

    /**
     * Transitions the session to {@link SessionStatus#CLOSED}.
     */
    public void close() {
        this.status = SessionStatus.CLOSED;
    }

    /**
     * Computes percentage response rate against enrolled student count.
     *
     * @param responseCount non-negative number of responses received
     * @return percentage between 0.0 and 100.0 (capped at 100.0)
     */
    public double calculateResponseRate(long responseCount) {
        if (responseCount < 0) {
            throw new IllegalArgumentException("responseCount must be >= 0");
        }
        return Math.min(100.0, (responseCount * 100.0) / enrolmentCount);
    }

    /**
     * Verifies that the recorded response count meets the configured anonymity threshold.
     *
     * @param responseCount    actual response count
     * @param minimumThreshold configured minimum response threshold
     * @throws InsufficientResponsesException if {@code responseCount < minimumThreshold}
     */
    public void ensureMinimumResponses(int responseCount, int minimumThreshold) {
        if (responseCount < minimumThreshold) {
            throw new InsufficientResponsesException(
                    "Session '" + title + "' has " + responseCount
                            + " responses, below the minimum anonymity threshold of " + minimumThreshold,
                    responseCount,
                    minimumThreshold);
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Session id must be positive");
        }
        this.id = id;
    }

    public Module getModule() {
        return module;
    }

    public final void setModule(Module module) {
        this.module = Objects.requireNonNull(module, "module must not be null");
    }

    public Lecturer getLecturer() {
        return lecturer;
    }

    public final void setLecturer(Lecturer lecturer) {
        this.lecturer = Objects.requireNonNull(lecturer, "lecturer must not be null");
    }

    public Semester getSemester() {
        return semester;
    }

    public final void setSemester(Semester semester) {
        this.semester = Objects.requireNonNull(semester, "semester must not be null");
    }

    public String getTitle() {
        return title;
    }

    public final void setTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Session title must not be blank");
        }
        this.title = title.trim();
    }

    public LocalDate getOpenDate() {
        return openDate;
    }

    public LocalDate getCloseDate() {
        return closeDate;
    }

    /**
     * Validates and sets the open and close dates together.
     *
     * @param openDate  inclusive opening date
     * @param closeDate inclusive closing date (not before openDate)
     */
    public final void setWindowDates(LocalDate openDate, LocalDate closeDate) {
        if (openDate == null || closeDate == null) {
            throw new IllegalArgumentException("Session openDate and closeDate must not be null");
        }
        if (closeDate.isBefore(openDate)) {
            throw new IllegalArgumentException("Session closeDate must not be before openDate");
        }
        this.openDate = openDate;
        this.closeDate = closeDate;
    }

    public int getEnrolmentCount() {
        return enrolmentCount;
    }

    public final void setEnrolmentCount(int enrolmentCount) {
        if (enrolmentCount <= 0) {
            throw new IllegalArgumentException("enrolmentCount must be positive");
        }
        this.enrolmentCount = enrolmentCount;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public final void setStatus(SessionStatus status) {
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public String getQrToken() {
        return qrToken;
    }

    public final void setQrToken(String qrToken) {
        if (qrToken == null || qrToken.isBlank()) {
            throw new IllegalArgumentException("qrToken must not be blank");
        }
        this.qrToken = qrToken.trim();
    }

    public List<Question> getQuestions() {
        return questions;
    }

    public final void setQuestions(List<Question> questions) {
        this.questions = questions == null ? List.of() : List.copyOf(questions);
    }
}
