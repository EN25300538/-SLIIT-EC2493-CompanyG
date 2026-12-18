package com.sliit.companyg.feedback.reporting;

import com.sliit.companyg.feedback.analysis.SessionAnalysisSummary;
import com.sliit.companyg.feedback.approval.Report;

/**
 * Contract for generating a formatted feedback report from analyzed session data.
 */
public interface ReportGenerator {

    /**
     * Generates a report binary (e.g., PDF) from {@code summary} and {@code report} metadata.
     *
     * @param summary analyzed session statistics and comments
     * @param report  report workflow metadata (status, approval details)
     * @return generated report bytes
     */
    byte[] generateReport(SessionAnalysisSummary summary, Report report);
}
