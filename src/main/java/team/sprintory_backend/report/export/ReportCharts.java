package team.sprintory_backend.report.export;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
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
    private static final Color BLUE = new Color(40, 82, 133);
    private static final Color ORANGE = new Color(185, 87, 30);
    private ReportCharts() {}

    static List<String> images(ExportDocument.Table table) throws IOException {
        if (table.chart() == null || table.rows().isEmpty()) return List.of();
        if (table.chart() == ExportDocument.Chart.WORKLOAD) return heatmaps(table.rows());
        var dataset = new DefaultCategoryDataset();
        int index = 0;
        for (var row : table.rows()) {
            if (row.get(0) == null) continue;
            if (Thread.currentThread().isInterrupted()) throw ExportException.tooLarge();
            // Include the index to prevent duplicate sprint names from overwriting categories.
            String label = row.get(0).toString();
            if (table.chart() == ExportDocument.Chart.VELOCITY) label = (++index) + ". " + label;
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
        JFreeChart chart = line ? ChartFactory.createLineChart(table.title(), null, y, dataset, PlotOrientation.VERTICAL, true, false, false)
                : ChartFactory.createBarChart(table.title(), null, y, dataset, PlotOrientation.VERTICAL, true, false, false);
        chart.setBackgroundPaint(Color.WHITE);
        var plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE); plot.setRangeGridlinePaint(new Color(210,210,210));
        plot.getRenderer().setSeriesPaint(0, BLUE); plot.getRenderer().setSeriesPaint(1, ORANGE);
        if (plot.getRenderer() instanceof LineAndShapeRenderer renderer) {
            renderer.setSeriesStroke(0, new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{7,5}, 0));
            renderer.setSeriesStroke(1, new BasicStroke(2.5f));
            renderer.setSeriesShapesVisible(0, false); renderer.setSeriesShapesVisible(1, true);
        }
        if (table.chart() == ExportDocument.Chart.VELOCITY && table.rows().get(0).get(4) instanceof Number average) {
            var marker = new ValueMarker(average.doubleValue());
            marker.setLabel("Average velocity: " + average);
            marker.setPaint(Color.DARK_GRAY); marker.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{6,4}, 0));
            plot.addRangeMarker(marker);
        }
        if (dataset.getColumnCount() > 25) plot.getDomainAxis().setTickLabelsVisible(false);
        else plot.getDomainAxis().setCategoryLabelPositions(CategoryLabelPositions.UP_45);
        var out = new ByteArrayOutputStream();
        ChartUtils.writeChartAsPNG(out, chart, 1100, 500);
        return List.of(uri(out));
    }

    private static List<String> heatmaps(List<List<Object>> rows) throws IOException {
        var people = new LinkedHashMap<Object,List<List<Object>>>();
        for (var row : rows) people.computeIfAbsent(row.get(0), k -> new ArrayList<>()).add(row);
        var groups = new ArrayList<>(people.values());
        List<String> images = new ArrayList<>();
        int weeks = groups.get(0).size();
        long encodedChars = 0;
        for (int start = 0; start < groups.size(); start += 20) {
            if (Thread.currentThread().isInterrupted()) throw ExportException.tooLarge();
            int count = Math.min(20, groups.size() - start);
            int nameWidth = 210, cell = 48, rowHeight = 29, width = nameWidth + cell * weeks + 12;
            var image = new BufferedImage(width, 65 + rowHeight * count, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.WHITE); g.fillRect(0, 0, image.getWidth(), image.getHeight());
                g.setColor(Color.BLACK); g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
                g.drawString("Weekly peak allocation (%)", 5, 18);
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
                for (int w=0; w<weeks; w++) {
                    String date = groups.get(0).get(w).get(2).toString();
                    g.drawString(date.substring(5), nameWidth + w * cell + 2, 40);
                }
                for (int i=0; i<count; i++) {
                    var person = groups.get(start+i); int y = 47+i*rowHeight;
                    String name = String.valueOf(person.get(0).get(1));
                    while (name.length() > 1 && g.getFontMetrics().stringWidth(name) > nameWidth-12) name = name.substring(0,name.length()-1);
                    g.setColor(Color.BLACK); g.drawString(name, 5, y+18);
                    for (int w=0; w<person.size(); w++) {
                        var row = person.get(w); int x = nameWidth + w*cell;
                        g.setColor(switch (row.get(7).toString()) {
                            case "OVERALLOCATED" -> new Color(246,190,185);
                            case "NEAR_FULL" -> new Color(250,220,145);
                            case "NORMAL" -> new Color(189,224,202);
                            default -> new Color(235,235,235);
                        });
                        g.fillRect(x,y,cell-2,rowHeight-2); g.setColor(Color.BLACK);
                        g.drawString(row.get(6).toString(),x+4,y+18);
                    }
                }
            } finally { g.dispose(); }
            var out = new ByteArrayOutputStream(); ImageIO.write(image,"png",out);
            String encoded = uri(out); encodedChars += encoded.length();
            if (encodedChars > 12L * 1024 * 1024) throw ExportException.tooLarge();
            images.add(encoded);
        }
        return images;
    }
    private static String uri(ByteArrayOutputStream out) { return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray()); }
}
