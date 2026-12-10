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
        assertEquals("Dec 10, 2026 at 07:15 +02:00 (Asia/Famagusta)", PdfReportLayout.generatedAt(doc));
        assertEquals(2, PdfReportLayout.filters(doc).size());
        assertEquals(new PdfReportLayout.Bar(45, "45% pts"), PdfReportLayout.bar(row("Story", 7, 4, 29, 13)));
        assertEquals(new PdfReportLayout.Bar(50, "50% tasks"), PdfReportLayout.bar(row("Task", 2, 1, 0, 0)));
        assertEquals(new PdfReportLayout.Bar(0, "—"), PdfReportLayout.bar(row("Empty", 0, 0, 0, 0)));
    }

    @Test void dateRangesPreserveAllDatesAndBooleansAreHumanReadable() {
        assertEquals("Dec 1–3, 2026; Dec 5, 2026", PdfReportLayout.compactDates(
                "2026-12-01; 2026-12-02; 2026-12-03; 2026-12-05"));
        assertEquals("Dec 1, 2026", PdfReportLayout.compactDates("2026-12-01"));
        assertEquals("bad-date", PdfReportLayout.compactDates("bad-date"));
        assertEquals("Yes", PdfReportLayout.display(true, "Current member"));
        assertEquals("false", PdfReportLayout.display("false", "Note")); // do not rewrite user-entered notes
    }

    @Test void datesFollowFrontendFormattingWithoutChangingTextOrCsv() {
        var date = java.time.LocalDate.of(2026, 12, 10);
        assertEquals("Dec 10, 2026", PdfReportLayout.display(date, "Date"));
        assertEquals("Dec 10, 2026", PdfReportLayout.display("2026-12-10", "From"));
        assertEquals("10 Dec", PdfReportLayout.shortDate(date));
        assertEquals("Start", PdfReportLayout.shortDate("Start"));
        assertEquals("2026-12-10", PdfReportLayout.display("2026-12-10", "Title"));
        assertEquals("2026-12-10", PdfReportLayout.display("2026-12-10", "Search"));
        assertEquals("Dec 31, 2025 – Jan 1, 2026", PdfReportLayout.compactDates("2025-12-31; 2026-01-01"));
        assertEquals("Not allocated", PdfReportLayout.display("NOT_ALLOCATED", "Level"));
        assertEquals("Working days only", PdfReportLayout.display("WORKING", "Days"));
        var sprint = table("sprint", "Sprint details", "Metric|Value", List.of(row("Start", date), row("Goal", "2026-12-10")));
        assertEquals("Dec 10, 2026", PdfReportLayout.displayCell(sprint, sprint.rows().get(0), 1));
        assertEquals("2026-12-10", PdfReportLayout.displayCell(sprint, sprint.rows().get(1), 1));
        assertEquals("2026-12-10", CsvReportExporter.cell(date));
    }

    @Test void completeProgressSummaryReplacesTableWithoutLosingValues() throws Exception {
        var summary = table("summary", "Summary", "Metric|Value", List.of(
                row("Total tasks", 7), row("Done tasks", 4), row("In progress tasks", 2), row("To do tasks", 1),
                row("Total points", 29), row("Done points", 13), row("In progress points", 11), row("To do points", 5),
                row("Unestimated tasks", 0), row("Completion basis", "POINTS"), row("Completion (%)", 45)));
        var doc = progress(List.of(summary));
        var layout = PdfReportLayout.progressSummary(doc);
        assertNotNull(layout);
        assertEquals("13 / 29 points (45%)", layout.completed());
        assertEquals("4 / 7 tasks", layout.tasks());
        assertEquals("13 / 29 points", layout.points());
        assertEquals(List.of("4", "2", "1"), layout.statuses().stream().map(PdfReportLayout.ProgressStatus::tasks).toList());
        assertEquals(List.of("13", "11", "5"), layout.statuses().stream().map(PdfReportLayout.ProgressStatus::points).toList());
        var pdf = new PdfReportExporter(System.getenv().getOrDefault("REPORT_EXPORT_FONT",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"));
        try (var parsed = Loader.loadPDF(pdf.render(doc).bytes())) {
            String text = new PDFTextStripper().getText(parsed).replaceAll("\\s+", " ");
            assertTrue(text.contains("13 / 29 points (45%)"), text);
            assertTrue(text.contains("4 / 7 tasks"), text);
            assertTrue(text.contains("2 tasks · 11 pts"), text);
            assertTrue(text.contains("1 task · 5 pts"), text);
            assertTrue(text.contains("Completion basis: Points"), text);
            assertTrue(text.contains("Unestimated tasks: 0"), text);
            assertFalse(text.contains("Total tasks"), text);
        }
        var incomplete = table("summary", "Summary", "Metric|Value", List.of(row("Total tasks", 7)));
        assertNull(PdfReportLayout.progressSummary(progress(List.of(incomplete))));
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
            assertTrue(text.contains("1 / 2 tasks"), text);
            assertTrue(text.contains("2 / 4 pts"), text);
            assertTrue(text.contains("Dec 10, 2026"), text);
            assertFalse(text.contains("2026-12-10"), text);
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
