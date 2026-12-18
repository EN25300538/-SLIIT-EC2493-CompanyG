package com.sliit.companyg.feedback.security;

import java.util.List;

public interface AuditLogRepository {

    AuditLog save(AuditLog auditLog);


    List<AuditLog> findByReportId(Long reportId);
    
    List<AuditLog> findAll();
}
