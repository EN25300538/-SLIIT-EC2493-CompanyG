package com.sliit.companyg.feedback.notification;

import com.sliit.companyg.feedback.approval.Report;

/**
 * Notification contract for delivering approved reports and alerting Administrators.
 */
public interface NotificationService {

    /**
     * Emails an {@code APPROVED} PDF report to the module's Lecturer in Charge.
     *
     * @param report approved report entity
     */
    void sendApprovedReport(Report report);

    /**
     * Alerts the Administrator about a threshold or delivery failure (no student data).
     *
     * @param subject alert subject
     * @param message alert details
     */
    void alertAdministrator(String subject, String message);
}
