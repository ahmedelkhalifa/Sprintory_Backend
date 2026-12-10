package team.sprintory_backend.report.export;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static team.sprintory_backend.report.export.ExportDocument.*;

class PdfReportLayoutTest {
    private static ExportDocument progress(List<Table> tables) {
        return new ExportDocument(1, "EXP", "Example project", "progress", "Progress",
                ZonedDateTime.parse("2026-12-10T07:15:47.123456789+02:00[Asia/Famagusta]"), "Example user",
                Map.of("From", "2026-11-11", "To", "2026-12-10", "Sprint ID", "All"), List.of(), tables);
    }

    @Test void metadataAndBreakdownFollowFrontendSemantics() {
        var summary = table("summary", "Summary", "Metric|Value", List.of(
                row("Completion (%)", 45), row("Total tasks", 7), row("Done tasks", 4),
                row("Total points", 29), row("Done points", 13), row("In progress tasks", 2)));
        var doc = progress(List.of(summary));
        assertEquals("45%", PdfReportLayout.metrics(doc).get(0).value());
        assertEquals(45, PdfReportLayout.overallProgress(doc).percent());
        assertEquals("4 / 7", PdfReportLayout.metrics(doc).get(1).value());
        assertEquals("2026-12-10 07:15:47 +02:00 (Asia/Famagusta)", PdfReportLayout.generatedAt(doc));
        assertEquals(2, PdfReportLayout.filters(doc).size());
        assertEquals(new PdfReportLayout.Bar(45, "45% pts"), PdfReportLayout.bar(row("Story", 7, 4, 29, 13)));
        assertEquals(new PdfReportLayout.Bar(50, "50% tasks"), PdfReportLayout.bar(row("Task", 2, 1, 0, 0)));
        assertEquals(new PdfReportLayout.Bar(0, "—"), PdfReportLayout.bar(row("Empty", 0, 0, 0, 0)));
    }

    @Test void dateRangesPreserveAllDatesAndBooleansAreHumanReadable() {
        assertEquals("2026-12-01 to 2026-12-03; 2026-12-05", PdfReportLayout.compactDates(
                "2026-12-01; 2026-12-02; 2026-12-03; 2026-12-05"));
        assertEquals("2026-12-01", PdfReportLayout.compactDates("2026-12-01"));
        assertEquals("bad-date", PdfReportLayout.compactDates("bad-date"));
        assertEquals("Yes", PdfReportLayout.display(true, "Current member"));
        assertEquals("false", PdfReportLayout.display("false", "Note")); // do not rewrite user-entered notes
    }

    @Test void emptyWideTableDoesNotSwitchOrientationAndAllTablesRemain() throws Exception {
        var summary = table("summary", "Summary", "Metric|Value", List.of(row("Completion (%)", 50)));
        var empty = table("milestones", "Milestones", "A|B|C|D|E|F|G|H|I", List.of());
        var byType = table("by-type", "By type", "Type|Total tasks|Done tasks|Total points|Done points",
                List.of(row("Story", 2, 1, 4, 2)));
        var doc = progress(List.of(summary, empty, byType));
        assertFalse(PdfReportLayout.landscape(doc));
        assertEquals(3, PdfReportLayout.orderedTables(doc).size());
        assertEquals(100, PdfReportLayout.widths(byType, true).stream().mapToInt(Integer::intValue).sum());
        var pdf = new PdfReportExporter(System.getenv().getOrDefault("REPORT_EXPORT_FONT",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"));
        try (var parsed = Loader.loadPDF(pdf.render(doc).bytes())) {
            assertEquals(1, parsed.getNumberOfPages(), "An empty wide section must not create another page");
            assertTrue(parsed.getPage(0).getMediaBox().getWidth() < parsed.getPage(0).getMediaBox().getHeight());
            String text = new PDFTextStripper().getText(parsed);
            assertTrue(text.contains("Milestones"), text);
            assertTrue(text.contains("50%"), text);
            assertTrue(text.contains("By type"), text);
        }
        var wide = table("wide", "Wide", "A|B|C|D|E|F|G", List.of(row(1,2,3,4,5,6,7)));
        assertTrue(PdfReportLayout.landscape(progress(List.of(summary, wide))));
    }

    @Test void chartIsPlacedBeforeProgressBreakdowns() {
        var trend = chart("trend", "Progress trend", "Week start|Week end|Created|Completed", List.of(row("2026-12-01", "2026-12-07", 7,4)), Chart.TREND);
        var summary = table("summary", "Summary", "Metric|Value", List.of(row("Total tasks", 7)));
        assertEquals(List.of(trend, summary), PdfReportLayout.orderedTables(progress(List.of(summary, trend))));
    }

    @Test void sprintAndTimeChartsUseTheAuthorizedTableValues() throws Exception {
        var sprint = table("summary", "Sprint totals", "Metric|Tasks|Points", List.of(row("Committed", 7, 29), row("Completed", 4, 13)));
        var time = table("by-user", "By person", "Person|Minutes|Hours", List.of(row("Example user", 90, 1.5)));
        var daily = table("by-day", "By day", "Date|Minutes|Hours", List.of(row("2026-12-10", 90, 1.5)));
        var template = progress(List.of());
        var sprintDoc = new ExportDocument(1,"EXP","Example","sprint-1","Sprint",template.generatedAt(),"User",Map.of(),List.of(),List.of(sprint));
        var timeDoc = new ExportDocument(1,"EXP","Example","time","Time",template.generatedAt(),"User",Map.of(),List.of(),List.of(time,daily));
        for (String image : List.of(ReportCharts.pdfImages(sprintDoc, sprint).get(0),
                ReportCharts.pdfImages(timeDoc, time).get(0), ReportCharts.pdfImages(timeDoc, daily).get(0))) {
            assertTrue(image.startsWith("data:image/png;base64,"));
            var bytes = java.util.Base64.getDecoder().decode(image.substring(image.indexOf(',')+1));
            var decoded = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            assertNotNull(decoded);
            assertEquals(1300, decoded.getWidth());
        }
        assertEquals(1, time.rows().size());
        assertEquals(90, time.rows().get(0).get(1));
    }
}
