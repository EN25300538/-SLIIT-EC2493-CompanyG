package com.sliit.companyg.feedback.reporting;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.awt.Font;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

/**
 * Generates JFreeChart PNG images for section average scores and rating distributions.
 */
@Component
public class ChartGenerator {

    private static final int CHART_WIDTH = 560;
    private static final int SECTION_CHART_WIDTH = 680;
    private static final int CHART_HEIGHT = 300;

    /**
     * Renders a bar chart of average scores per feedback section as PNG bytes.
     */
    public byte[] createSectionAverageChartBytes(Map<String, Double> sectionScores, String title) throws IOException {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        if (sectionScores != null) {
            sectionScores.forEach((section, score) -> dataset.addValue(score, "Average Score", section));
        }
        JFreeChart chart = ChartFactory.createBarChart(
                title,
                "Section",
                "Mean Score (1-5)",
                dataset,
                PlotOrientation.VERTICAL,
                false,
                false,
                false);
        chart.setBackgroundPaint(Color.WHITE);
        chart.getCategoryPlot().getDomainAxis().setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        return toPngBytes(chart, SECTION_CHART_WIDTH);
    }

    /**
     * Renders a bar chart of overall rating distribution (1 to 5) as PNG bytes.
     */
    public byte[] createRatingDistributionChartBytes(Map<Integer, Long> distribution, String title) throws IOException {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        if (distribution != null) {
            distribution.forEach((rating, count) ->
                    dataset.addValue(count, "Responses", "Rating " + rating));
        }
        JFreeChart chart = ChartFactory.createBarChart(
                title,
                "Rating",
                "Response Count",
                dataset,
                PlotOrientation.VERTICAL,
                false,
                false,
                false);
        chart.setBackgroundPaint(Color.WHITE);
        return toPngBytes(chart, CHART_WIDTH);
    }

    private byte[] toPngBytes(JFreeChart chart, int width) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ChartUtils.writeChartAsPNG(out, chart, width, CHART_HEIGHT);
            return out.toByteArray();
        }
    }
}
