package team.sprintory_backend.report.export;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.data.category.DefaultCategoryDataset;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;

/** Charts consume the same rows as the numerical tables. No fetching resources or recalculating report values. */
final class ReportCharts {
    // Sprintory light-theme tokens (frontend src/theme/theme.js).
    private static final Color BLUE = Color.decode("#0C66E4");
    private static final Color SLATE = Color.decode("#626F86");
    private static final Color TEXT = Color.decode("#172B4D");
    private static final Color MUTED = Color.decode("#44546F");
    private static final Color GRID = Color.decode("#DFE1E6");
    private static final Color AMBER = Color.decode("#A54800");
    private ReportCharts() {}

    /** Additional PDF-only visual summaries from the existing authorized numerical rows. */
    static List<String> pdfImages(ExportDocument doc, ExportDocument.Table table) throws IOException {
        if (table.chart() != null) return images(table);
        var dataset = new DefaultCategoryDataset();
        String unit;
        boolean horizontal;
        if (doc.reportName().equals("Sprint") && table.key().equals("summary")
                && table.headers().equals(List.of("Metric", "Tasks", "Points"))) {
            unit = "Story points"; horizontal = false;
            for (var row : table.rows()) if (row.get(2) instanceof Number number)
                dataset.addValue(number, "Points", row.get(0).toString());
        } else if (doc.reportName().equals("Time") && table.key().equals("by-user")
                && table.headers().equals(List.of("Person", "Minutes", "Hours"))) {
            unit = "Hours"; horizontal = true;
            // Bounded chart, complete underlying table. Index prevents duplicate display names merging.
            var sorted = table.rows().stream().filter(r -> r.get(2) instanceof Number)
                    .sorted(java.util.Comparator.comparingDouble((List<Object> r) -> ((Number) r.get(2)).doubleValue()).reversed())
                    .limit(8).toList();
            for (var row : sorted) dataset.addValue((Number) row.get(2), "Hours", uniqueLabel(dataset, shortLabel(row.get(0))));
        } else if (doc.reportName().equals("Time") && table.key().equals("by-day")
                && table.headers().equals(List.of("Date", "Minutes", "Hours"))) {
            // Long date ranges retain all numerical rows; do not generate unreadable charts.
            if (table.rows().size() > 31) return List.of();
            unit = "Hours"; horizontal = false;
            var sorted = table.rows().stream().sorted(java.util.Comparator.comparing(r -> String.valueOf(r.get(0)))).toList();
            for (var row : sorted) if (row.get(2) instanceof Number number)
                dataset.addValue(number, "Hours", chartDate(dataset, row.get(0)));
        } else return List.of();
        if (dataset.getColumnCount() == 0) return List.of();
        var chart = ChartFactory.createBarChart(null, null, unit, dataset,
                horizontal ? PlotOrientation.HORIZONTAL : PlotOrientation.VERTICAL, false, false, false);
        if (doc.reportName().equals("Time") && table.key().equals("by-user") && table.rows().size() > 8)
            chart.addSubtitle(new org.jfree.chart.title.TextTitle("Top 8 by hours; all people listed below", new Font(Font.SANS_SERIF, Font.PLAIN, 23)));
        style(chart);
        chart.getCategoryPlot().getRenderer().setSeriesPaint(0, BLUE);
        if (!horizontal && dataset.getColumnCount() > 7)
            chart.getCategoryPlot().getDomainAxis().setCategoryLabelPositions(CategoryLabelPositions.UP_45);
        return List.of(png(chart, 1300, horizontal ? Math.max(250, 85 + dataset.getColumnCount() * 34) : 335));
    }

    private static String uniqueLabel(DefaultCategoryDataset dataset, String label) {
        String candidate = label;
        for (int i = 2; dataset.getColumnIndex(candidate) >= 0; i++) candidate = label + " (" + i + ")";
        return candidate;
    }

    private static String chartDate(DefaultCategoryDataset dataset, Object value) {
        String label = PdfReportLayout.shortDate(value);
        if (dataset.getColumnIndex(label) >= 0) label = PdfReportLayout.dateLabel(value);
        return uniqueLabel(dataset, label);
    }

    private static String shortLabel(Object value) {
        if (value == null) return "Unassigned";
        String s = value.toString();
        return s.codePointCount(0, s.length()) <= 32 ? s : s.substring(0, s.offsetByCodePoints(0, 29)) + "...";
    }

    static List<String> images(ExportDocument.Table table) throws IOException {
        if (table.chart() == null || table.rows().isEmpty()) return List.of();
        if (table.chart() == ExportDocument.Chart.WORKLOAD) return heatmaps(table.rows());
        var dataset = new DefaultCategoryDataset();
        for (var row : table.rows()) {
            if (row.get(0) == null) continue;
            if (Thread.currentThread().isInterrupted()) throw ExportException.tooLarge();
            String label = table.chart() == ExportDocument.Chart.VELOCITY
                    ? uniqueLabel(dataset, shortLabel(row.get(0))) : chartDate(dataset, row.get(0));
            if (table.chart() == ExportDocument.Chart.TREND) {
                dataset.addValue((Number) row.get(2), "Created", label);
                dataset.addValue((Number) row.get(3), "Completed", label);
            } else {
                dataset.addValue((Number) row.get(1), table.chart() == ExportDocument.Chart.BURNDOWN ? "Ideal" : "Committed", label);
                dataset.addValue((Number) row.get(2), table.chart() == ExportDocument.Chart.BURNDOWN ? "Actual" : "Completed", label);
            }
        }
        if (dataset.getColumnCount() == 0) return List.of();
        boolean line = table.chart() == ExportDocument.Chart.BURNDOWN;
        String y = table.chart() == ExportDocument.Chart.TREND ? "Tasks" : table.chart() == ExportDocument.Chart.VELOCITY ? "Points" : "Remaining work";
        JFreeChart chart = line ? ChartFactory.createLineChart(null, null, y, dataset, PlotOrientation.VERTICAL, true, false, false)
                : ChartFactory.createBarChart(null, null, y, dataset, PlotOrientation.VERTICAL, true, false, false);
        style(chart);
        var plot = chart.getCategoryPlot();
        plot.getRenderer().setSeriesPaint(0, SLATE); plot.getRenderer().setSeriesPaint(1, BLUE);
        if (plot.getRenderer() instanceof LineAndShapeRenderer renderer) {
            renderer.setSeriesStroke(0, new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{7,5}, 0));
            renderer.setSeriesStroke(1, new BasicStroke(2.5f));
            renderer.setSeriesShapesVisible(0, false); renderer.setSeriesShapesVisible(1, true);
        }
        if (table.chart() == ExportDocument.Chart.VELOCITY && table.rows().get(0).get(4) instanceof Number average) {
            var marker = new ValueMarker(average.doubleValue());
            marker.setLabel("Average velocity: " + average);
            marker.setPaint(AMBER); marker.setLabelPaint(AMBER); marker.setLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 23)); marker.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{6,4}, 0));
            plot.addRangeMarker(marker);
        }
        if (dataset.getColumnCount() > 25) plot.getDomainAxis().setTickLabelsVisible(false);
        else if (dataset.getColumnCount() > 7) plot.getDomainAxis().setCategoryLabelPositions(CategoryLabelPositions.UP_45);
        return List.of(png(chart, 1300, 420));
    }

    private static void style(JFreeChart chart) {
        chart.setBackgroundPaint(Color.WHITE);
        if (chart.getTitle() != null) {
            chart.getTitle().setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
            chart.getTitle().setPaint(TEXT);
        }
        if (chart.getLegend() != null) {
            chart.getLegend().setItemFont(new Font(Font.SANS_SERIF, Font.PLAIN, 23));
            chart.getLegend().setItemPaint(MUTED);
        }
        var plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE); plot.setOutlineVisible(false);
        plot.setRangeGridlinePaint(GRID);
        plot.setRangeGridlineStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{3f,3f}, 0f));
        plot.getDomainAxis().setAxisLinePaint(GRID);
        plot.getDomainAxis().setTickMarksVisible(false);
        plot.getRangeAxis().setAxisLineVisible(false);
        plot.getRangeAxis().setTickMarksVisible(false);
        plot.getDomainAxis().setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 23));
        plot.getDomainAxis().setTickLabelPaint(MUTED);
        plot.getRangeAxis().setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 23));
        plot.getRangeAxis().setTickLabelPaint(MUTED);
        plot.getRangeAxis().setLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 23));
        plot.getRangeAxis().setLabelPaint(MUTED);
        if (plot.getRenderer() instanceof BarRenderer bars) {
            bars.setBarPainter(new StandardBarPainter()); bars.setShadowVisible(false);
            bars.setMaximumBarWidth(0.13); bars.setItemMargin(0.06);
        }
    }
    private static String png(JFreeChart chart, int width, int height) throws IOException {
        var out = new ByteArrayOutputStream();
        ChartUtils.writeChartAsPNG(out, chart, width, height);
        return uri(out);
    }

    private static List<String> heatmaps(List<List<Object>> rows) throws IOException {
        var people = new LinkedHashMap<Object,List<List<Object>>>();
        for (var row : rows) people.computeIfAbsent(row.get(0), k -> new ArrayList<>()).add(row);
        var groups = new ArrayList<>(people.values());
        List<String> images = new ArrayList<>();
        int weeks = groups.get(0).size();
        long encodedChars = 0;
        // Split both axes so names and weekly labels stay legible in 26-week exports.
        for (int start = 0; start < groups.size(); start += 10) {
            for (int weekStart = 0; weekStart < weeks; weekStart += 13) {
                if (Thread.currentThread().isInterrupted()) throw ExportException.tooLarge();
                int count = Math.min(10, groups.size() - start);
                int shown = Math.min(13, weeks - weekStart);
                int nameWidth = 290, rowHeight = 32, width = 1300, cell = (width - nameWidth - 8) / shown;
                var image = new BufferedImage(width, 92 + rowHeight * count, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = image.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g.setColor(Color.WHITE); g.fillRect(0, 0, image.getWidth(), image.getHeight());
                    g.setColor(TEXT); g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 19));
                    g.drawString("Weekly peak allocation (%)", 5, 23);
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
                    g.setColor(MUTED);
                    g.drawString("Gray: unallocated   Green: normal   Amber: near full   Red: overallocated", 5, 46);
                    for (int w=0; w<shown; w++) {
                        String date = groups.get(0).get(weekStart+w).get(2).toString();
                        g.drawString(PdfReportLayout.shortDate(date), nameWidth + w * cell + 4, 76);
                    }
                    for (int i=0; i<count; i++) {
                        var person = groups.get(start+i); int y = 84+i*rowHeight;
                        String name = String.valueOf(person.get(0).get(1));
                        if (g.getFontMetrics().stringWidth(name) > nameWidth-18) {
                            while (!name.isEmpty() && g.getFontMetrics().stringWidth(name + "...") > nameWidth-18)
                                name = name.substring(0, name.offsetByCodePoints(name.length(), -1));
                            name += "...";
                        }
                        g.setColor(TEXT); g.drawString(name, 5, y+21);
                        for (int w=0; w<shown && weekStart+w<person.size(); w++) {
                            var row = person.get(weekStart+w); int x = nameWidth + w*cell;
                            g.setColor(switch (row.get(7).toString()) {
                                case "OVERALLOCATED" -> Color.decode("#FFD5D2");
                                case "NEAR_FULL" -> Color.decode("#F8E6A0");
                                case "NORMAL" -> Color.decode("#BAF3DB");
                                default -> Color.decode("#F1F2F4");
                            });
                            g.fillRect(x,y,cell-2,rowHeight-2); g.setColor(TEXT);
                            g.drawString(row.get(6).toString() + "%",x+4,y+21);
                        }
                    }
                } finally { g.dispose(); }
                var out = new ByteArrayOutputStream(); ImageIO.write(image,"png",out);
                String encoded = uri(out); encodedChars += encoded.length();
                if (encodedChars > 12L * 1024 * 1024) throw ExportException.tooLarge();
                images.add(encoded);
            }
        }
        return images;
    }
    private static String uri(ByteArrayOutputStream out) { return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray()); }
}
