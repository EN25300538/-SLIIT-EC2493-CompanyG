package com.sliit.companyg.feedback.reporting;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sliit.companyg.feedback.analysis.CommentSummary;
import com.sliit.companyg.feedback.analysis.SessionAnalysisSummary;
import com.sliit.companyg.feedback.approval.Report;
import com.sliit.companyg.feedback.config.AppConfig;
import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.QuestionAnalysis;
import com.sliit.companyg.feedback.domain.QuestionType;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * OpenPDF implementation of {@link ReportGenerator} consuming real {@link SessionAnalysisSummary}
 * data from {@link com.sliit.companyg.feedback.analysis.ScoreService}.
 */
@Component
public class PdfReportGenerator implements ReportGenerator {

    private static final Font TITLE_FONT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, Color.DARK_GRAY);
    private static final Font HEADING_FONT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new Color(24, 62, 112));
    private static final Font SUBHEADING_FONT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.BLACK);
    private static final Font BODY_FONT = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
    private static final Font TABLE_HEADER_FONT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);

    private final ChartGenerator chartGenerator;
    private final AppConfig appConfig;

    public PdfReportGenerator(ChartGenerator chartGenerator, AppConfig appConfig) {
        this.chartGenerator = Objects.requireNonNull(chartGenerator, "chartGenerator must not be null");
        this.appConfig = Objects.requireNonNull(appConfig, "appConfig must not be null");
    }

    @Override
    public byte[] generateReport(SessionAnalysisSummary summary, Report report) {
        Objects.requireNonNull(summary, "summary must not be null");
        Objects.requireNonNull(report, "report must not be null");

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 40, 40, 45, 45);
            PdfWriter.getInstance(document, out);
            document.open();

            addCoverPage(document, summary, report);
            addExecutiveSummary(document, summary);
            addSectionResultsAndCharts(document, summary);
            document.newPage();
            addHighlights(document, summary);
            addCommentsAppendix(document, summary);
            addMethodologyNote(document);

            document.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new ReportGenerationException("Failed to generate PDF report for session " + report.getSessionId(), e);
        }
    }

    private void addCoverPage(Document doc, SessionAnalysisSummary summary, Report report) throws DocumentException {
        FeedbackSession session = summary.getSession();
        Paragraph faculty = new Paragraph("SLIIT Faculty of Engineering", HEADING_FONT);
        faculty.setAlignment(Element.ALIGN_CENTER);
        doc.add(faculty);

        Paragraph title = new Paragraph("Anonymous Student Feedback Report", TITLE_FONT);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingBefore(14);
        title.setSpacingAfter(24);
        doc.add(title);

        PdfPTable meta = new PdfPTable(2);
        meta.setWidthPercentage(90);
        meta.setWidths(new float[]{1.4f, 2.6f});
        addMetaRow(meta, "Module", session.getModule().getCode() + " - " + session.getModule().getName());
        addMetaRow(meta, "Academic Level", "Year " + session.getModule().getLevel());
        addMetaRow(meta, "Semester", session.getSemester().getName() + " (" + session.getSemester().getCode() + ")");
        addMetaRow(meta, "Lecturer in Charge", session.getLecturer().getFullName() + " (" + session.getLecturer().getEmail() + ")");
        addMetaRow(meta, "Session", session.getTitle());
        addMetaRow(meta, "Report Date", LocalDate.now().toString());
        addMetaRow(meta, "Approval Status", report.getStatus().name());
        if (report.getReviewedAt() != null) {
            addMetaRow(meta, "Reviewed On", report.getReviewedAt().toLocalDate().toString());
        }
        doc.add(meta);
        doc.newPage();
    }

    private void addExecutiveSummary(Document doc, SessionAnalysisSummary summary) throws DocumentException {
        doc.add(sectionHeading("1. Executive Summary"));
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        addHeaderCells(table, "Enrolment", "Responses", "Response Rate", "Overall Score");
        table.addCell(new Phrase(String.valueOf(summary.getEnrolmentCount()), BODY_FONT));
        table.addCell(new Phrase(String.valueOf(summary.getResponseCount()), BODY_FONT));
        table.addCell(new Phrase(String.format("%.1f%%", summary.getResponseRate()), BODY_FONT));
        table.addCell(new Phrase(String.format("%.2f / 5.00", summary.getOverallScore()), BODY_FONT));
        doc.add(table);
        doc.add(new Paragraph(" ", BODY_FONT));
    }

    private void addSectionResultsAndCharts(Document doc, SessionAnalysisSummary summary)
            throws DocumentException, IOException {
        doc.add(sectionHeading("2. Section-by-Section Results & Charts"));

        PdfPTable sectionTable = new PdfPTable(2);
        sectionTable.setWidthPercentage(100);
        addHeaderCells(sectionTable, "Section", "Mean Score (1-5)");
        for (Map.Entry<String, Double> entry : summary.getSectionScores().entrySet()) {
            sectionTable.addCell(new Phrase(entry.getKey(), BODY_FONT));
            sectionTable.addCell(new Phrase(String.format("%.2f", entry.getValue()), BODY_FONT));
        }
        doc.add(sectionTable);
        doc.add(new Paragraph(" ", BODY_FONT));

        PdfPTable qTable = new PdfPTable(6);
        qTable.setWidthPercentage(100);
        qTable.setWidths(new float[]{3.2f, 0.8f, 0.9f, 0.9f, 0.9f, 0.9f});
        addHeaderCells(qTable, "Rating Question", "N", "Mean", "Median", "Mode", "StdDev");
        for (QuestionAnalysis qa : summary.getQuestionAnalyses()) {
            if (qa.getQuestionType() == QuestionType.RATING) {
                qTable.addCell(new Phrase(qa.getQuestionText(), BODY_FONT));
                qTable.addCell(new Phrase(String.valueOf(qa.getCount()), BODY_FONT));
                qTable.addCell(new Phrase(String.format("%.2f", qa.getMean()), BODY_FONT));
                qTable.addCell(new Phrase(String.format("%.2f", qa.getMedian()), BODY_FONT));
                qTable.addCell(new Phrase(qa.getModes().toString(), BODY_FONT));
                qTable.addCell(new Phrase(String.format("%.2f", qa.getStandardDeviation()), BODY_FONT));
            }
        }
        doc.add(qTable);

        if (!summary.getSectionScores().isEmpty()) {
            byte[] sectionChart = chartGenerator.createSectionAverageChartBytes(
                    summary.getSectionScores(), "Average Score per Section");
            embedChart(doc, sectionChart);
        }

        Map<Integer, Long> aggregateDistribution = aggregateRatingDistribution(summary.getQuestionAnalyses());
        if (!aggregateDistribution.isEmpty()) {
            byte[] distChart = chartGenerator.createRatingDistributionChartBytes(
                    aggregateDistribution, "Overall Rating Distribution (1-5)");
            embedChart(doc, distChart);
        }
    }

    private void addHighlights(Document doc, SessionAnalysisSummary summary) throws DocumentException {
        doc.add(sectionHeading("3. Key Highlights"));
        doc.add(new Paragraph("Top Strengths:", SUBHEADING_FONT));
        for (QuestionAnalysis qa : summary.getTopStrengths()) {
            doc.add(new Paragraph(String.format("• [%.2f] %s", qa.getMean(), qa.getQuestionText()), BODY_FONT));
        }

        Paragraph impHeader = new Paragraph("Areas for Improvement:", SUBHEADING_FONT);
        impHeader.setSpacingBefore(10);
        doc.add(impHeader);
        for (QuestionAnalysis qa : summary.getAreasForImprovement()) {
            doc.add(new Paragraph(String.format("• [%.2f] %s", qa.getMean(), qa.getQuestionText()), BODY_FONT));
        }
        doc.add(new Paragraph(" ", BODY_FONT));
    }

    private void addCommentsAppendix(Document doc, SessionAnalysisSummary summary) throws DocumentException {
        CommentSummary cs = summary.getCommentSummary();
        doc.add(sectionHeading("4. Anonymous Comments Appendix"));
        doc.add(new Paragraph(String.format(
                "Total Comments: %d | Positive: %d | Neutral: %d | Negative: %d",
                cs.getTotalComments(), cs.getPositiveCount(), cs.getNeutralCount(), cs.getNegativeCount()),
                BODY_FONT));

        if (!cs.getKeywordFrequencies().isEmpty()) {
            String topKeywords = cs.getKeywordFrequencies().entrySet().stream()
                    .limit(8)
                    .map(e -> e.getKey() + " (" + e.getValue() + ")")
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
            doc.add(new Paragraph("Top Themes/Keywords: " + topKeywords, BODY_FONT));
        }

        for (CommentSummary.TaggedComment tc : cs.getTaggedComments()) {
            doc.add(new Paragraph("[" + tc.getSentiment() + "] " + tc.getText(), BODY_FONT));
        }
        doc.add(new Paragraph(" ", BODY_FONT));
    }

    private void addMethodologyNote(Document doc) throws DocumentException {
        doc.add(sectionHeading("5. Methodology & Anonymity Note"));
        doc.add(new Paragraph(
                "All statistics (count, mean, median, mode, sample standard deviation) were computed from "
                        + "anonymous response records. Single-use access codes are stored separately with no "
                        + "linking keys or timestamps. Reports are generated only when response count meets the "
                        + "configured minimum anonymity threshold (" + appConfig.getMinimumResponseThreshold() + ").",
                BODY_FONT));
    }

    private Map<Integer, Long> aggregateRatingDistribution(List<QuestionAnalysis> analyses) {
        Map<Integer, Long> total = new LinkedHashMap<>();
        for (QuestionAnalysis qa : analyses) {
            if (qa.getQuestionType() == QuestionType.RATING) {
                qa.getRatingDistribution().forEach((rating, count) -> total.merge(rating, count, Long::sum));
            }
        }
        return total;
    }

    private void embedChart(Document doc, byte[] pngBytes) throws DocumentException, IOException {
        Image img = Image.getInstance(pngBytes);
        img.scaleToFit(515, 260);
        img.setAlignment(Element.ALIGN_CENTER);
        img.setSpacingBefore(10);
        img.setSpacingAfter(10);
        doc.add(img);
    }

    private Paragraph sectionHeading(String title) {
        Paragraph p = new Paragraph(title, HEADING_FONT);
        p.setSpacingBefore(12);
        p.setSpacingAfter(8);
        return p;
    }

    private void addHeaderCells(PdfPTable table, String... headers) {
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, TABLE_HEADER_FONT));
            cell.setBackgroundColor(new Color(24, 62, 112));
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private void addMetaRow(PdfPTable table, String label, String value) {
        PdfPCell keyCell = new PdfPCell(new Phrase(label, SUBHEADING_FONT));
        keyCell.setPadding(5);
        PdfPCell valCell = new PdfPCell(new Phrase(value == null ? "" : value, BODY_FONT));
        valCell.setPadding(5);
        table.addCell(keyCell);
        table.addCell(valCell);
    }
}
