package com.sliit.companyg.feedback.approval;

import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.reporting.ReportFileStorage;
import com.sliit.companyg.feedback.reporting.ReportGenerationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Stores a separate PDF for each review decision using the group's report naming convention. */
@Component
public class ReportRevisionStorage {
    private static final Logger log = LoggerFactory.getLogger(ReportRevisionStorage.class);
    private final Path directory;
    private final ReportFileStorage fileNames;

    public ReportRevisionStorage(AppConfig config, ReportFileStorage fileNames) {
        this.directory = Path.of(config.getReportsDir()).toAbsolutePath().normalize();
        this.fileNames = fileNames;
    }

    /** Saves the new revision and removes it if the surrounding review transaction rolls back. */
    public void save(FeedbackSession session, Report report, byte[] pdf) {
        if (pdf == null || pdf.length == 0) {
            throw new ReportGenerationException("The generated report is empty");
        }
        String fileName = fileNames.buildReportFileName(session);
        String prefix = fileName.substring(0, fileName.length() - ".pdf".length())
                + "_" + session.getId() + "_" + report.getStatus().name() + "_";
        try {
            Files.createDirectories(directory);
            // The name is reserved atomically, even for repeated reviews of the same session.
            Path revision = Files.createTempFile(directory, prefix, ".pdf");
            try {
                if (TransactionSynchronizationManager.isSynchronizationActive()) {
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            if (status == STATUS_ROLLED_BACK) deleteIncompleteRevision(revision);
                        }
                    });
                }
                Files.write(revision, pdf);
                report.setFileName(revision.getFileName().toString());
                report.setFilePath(revision.toString());
            } catch (IOException | RuntimeException ex) {
                deleteIncompleteRevision(revision);
                throw ex;
            }
        } catch (IOException ex) {
            throw new ReportGenerationException("Could not store the review PDF", ex);
        }
    }

    private void deleteIncompleteRevision(Path revision) {
        try {
            Files.deleteIfExists(revision);
        } catch (IOException ex) {
            log.warn("Could not remove incomplete report revision {}", revision, ex);
        }
    }
}
