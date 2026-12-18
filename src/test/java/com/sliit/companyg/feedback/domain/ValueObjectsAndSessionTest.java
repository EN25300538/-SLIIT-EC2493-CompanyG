package com.sliit.companyg.feedback.domain;

import com.sliit.companyg.feedback.domain.exception.DuplicateSubmissionException;
import com.sliit.companyg.feedback.domain.exception.InsufficientResponsesException;
import com.sliit.companyg.feedback.domain.exception.InvalidAccessCodeException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ValueObjectsAndSessionTest {

    @Test
    void answerAndResponseAreImmutableValueObjects() {
        Answer a1 = Answer.ofRating(1L, 5);
        Answer a2 = Answer.ofRating(1L, 5);
        assertEquals(a1, a2);
        assertEquals(a1.hashCode(), a2.hashCode());
        assertFalse(a1.isEmpty());
        assertTrue(Answer.ofText(2L, "   ").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> Answer.ofRating(0L, 4));
        assertThrows(IllegalArgumentException.class, () -> Answer.ofMultipleChoice(1L, " "));

        List<Answer> mutable = new ArrayList<>();
        mutable.add(a1);
        Response response = Response.anonymous(10L, mutable);
        mutable.add(Answer.ofText(2L, "added later"));

        assertEquals(1, response.getAnswers().size());
        assertThrows(UnsupportedOperationException.class, () -> response.getAnswers().add(a2));
        assertNotNull(response.getId());
        assertEquals(LocalDate.now(), response.getSubmissionDate());
        assertThrows(IllegalArgumentException.class, () -> Response.anonymous(10L, List.of()));
    }

    @Test
    void moduleLecturerSemesterAndSessionEnforceDomainRules() {
        Module module = new Module(1L, "ec2493", "Object Oriented Programming", 2, "EEE", true);
        assertEquals("EC2493", module.getCode());
        assertThrows(IllegalArgumentException.class, () -> module.setLevel(5));

        Lecturer lecturer = new Lecturer(1L, "LIC-1", "Dr. Nimali", "NIMALI@SLIIT.LK", "EEE", true);
        assertEquals("nimali@sliit.lk", lecturer.getEmail());
        assertThrows(IllegalArgumentException.class, () -> lecturer.setEmail("not-an-email"));

        Semester semester = new Semester(
                1L, "2026-S2", "2026 Semester 2",
                LocalDate.of(2026, 7, 13), LocalDate.of(2026, 12, 20), true);
        assertThrows(IllegalArgumentException.class, () -> semester.setDateRange(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1)));

        FeedbackSession session = new FeedbackSession(
                1L, module, lecturer, semester, "End-Semester Feedback",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15),
                40, SessionStatus.SCHEDULED, "QR-123", List.of());

        assertFalse(session.isAcceptingSubmissions(LocalDate.of(2026, 12, 5)));
        session.open();
        assertTrue(session.isAcceptingSubmissions(LocalDate.of(2026, 12, 5)));
        assertFalse(session.isAcceptingSubmissions(LocalDate.of(2026, 12, 20)));
        session.close();
        assertEquals(SessionStatus.CLOSED, session.getStatus());

        assertEquals(50.0, session.calculateResponseRate(20), 0.001);
        assertDoesNotThrow(() -> session.ensureMinimumResponses(5, 5));

        InsufficientResponsesException ex = assertThrows(
                InsufficientResponsesException.class,
                () -> session.ensureMinimumResponses(3, 5));
        assertEquals(3, ex.getActualResponses());
        assertEquals(5, ex.getMinimumRequired());
    }

    @Test
    void accessCodeAndCustomExceptionsBehaveCorrectly() {
        AccessCode code = new AccessCode(null, 1L, "CODE-101", false);
        assertFalse(code.isUsed());
        code.markUsed();
        assertTrue(code.isUsed());
        assertThrows(IllegalArgumentException.class, () -> code.setCode("  "));

        assertEquals("used", new DuplicateSubmissionException("used").getMessage());
        assertEquals("bad", new InvalidAccessCodeException("bad").getMessage());
    }
}
