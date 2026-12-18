package com.sliit.companyg.feedback;

import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.approval.ReportStatus;
import com.sliit.companyg.feedback.domain.exception.ReportNotApprovedException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ApprovalStateTransitionTest {
    @Test
    void rejectsInvalidTransitionsAndRetainsValidDecision() {
        Report report = Report.draft(1L, "sample.pdf", "sample.pdf");
        assertThrows(ReportNotApprovedException.class, () -> report.approve(2L, "Too early"));
        report.submitForApproval();
        assertThrows(IllegalArgumentException.class, () -> report.approve(2L, " "));
        assertThrows(IllegalArgumentException.class, () -> report.reject(2L, " "));
        report.reject(2L, "Needs a correction");
        assertEquals(ReportStatus.REJECTED, report.getStatus());
        report.submitForApproval();
        assertNull(report.getReviewComment());
        report.approve(2L, "Reviewed");
        assertEquals(ReportStatus.APPROVED, report.getStatus());
        assertEquals("Reviewed", report.getReviewComment());
        assertThrows(ReportNotApprovedException.class, () -> report.reject(2L, "Too late"));
    }
}
