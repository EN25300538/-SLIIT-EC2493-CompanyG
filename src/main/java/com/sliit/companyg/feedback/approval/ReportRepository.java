package com.sliit.companyg.feedback.approval;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for generated {@link Report} metadata and approval/delivery states.
 */
public interface ReportRepository {

    Optional<Report> findById(Long id);

    Optional<Report> findBySessionId(Long sessionId);

    List<Report> findByStatus(ReportStatus status);

    List<Report> findAll();

    Report save(Report report);
}
