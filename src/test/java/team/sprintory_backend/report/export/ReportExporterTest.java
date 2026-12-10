package team.sprintory_backend.report.export;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import team.sprintory_backend.exceptionHandler.BadRequestException;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static team.sprintory_backend.report.export.ExportDocument.*;

class ReportExporterTest {
    private static ExportDocument document(String report, List<Table> tables, List<String> notices) {
        return new ExportDocument(1,"PMP","Ünal's façade <&>",report,"Sample report",ZonedDateTime.parse("2026-12-03T10:00:00+02:00"),"Test User",Map.of("From","2026-12-01"),notices,tables);
    }
    private static PdfReportExporter pdf() {
        return new PdfReportExporter("");
    }
    @Test void csvSingleTableHasBomMetadataAndFormulaProtection() throws Exception {
        var doc = document("velocity",List.of(table("velocity","Velocity","Name|Amount",List.of(row("=SUM(1,2)",-4),row("Ünal's façade",5),row("quote\"\nline",6)))),List.of());
        var result = new CsvReportExporter().render(doc);
        assertEquals("PMP_velocity_2026-12-03.csv",result.filename());
        assertEquals("text/csv;charset=UTF-8",result.contentType());
        String csv = new String(result.bytes(),StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\ufeffProject,Project key,Report,"));
        assertTrue(csv.contains("\"'=SUM(1,2)\",-4"));
        assertTrue(csv.contains("Ünal's façade"));
        assertTrue(csv.contains("\"quote\"\"\nline\""));
    }
    @Test void multiTableCsvIsZipAndEveryFileHasBom() throws Exception {
        var doc = document("progress",List.of(table("summary","Summary","Key|Value",List.of(row("Tasks",3))),table("trend","Trend","Date|Total",List.of(row("2026-12-03",2)))),List.of("A notice"));
        var result = new CsvReportExporter().render(doc);
        assertEquals("application/zip",result.contentType());
        assertEquals("PMP_progress_2026-12-03.zip",result.filename());
        var names = new ArrayList<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(result.bytes()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName()); String content = new String(zip.readAllBytes(),StandardCharsets.UTF_8);
                assertTrue(content.startsWith("\ufeff"));
                if (entry.getName().equals("info.csv")) {
                    assertTrue(content.contains("Exported by,Test User"));
                    assertTrue(content.contains("From,2026-12-01"));
                    assertTrue(content.contains("Notice,A notice"));
                }
            }
        }
        assertEquals(List.of("info.csv","summary.csv","trend.csv"),names);
    }
    @Test void csvSanitizesTextNotNumbers() {
        for (String value : List.of("=1","+1","-1","@x","  =1","\t=1","\rfoo","＝1")) assertEquals("'"+value,CsvReportExporter.cell(value));
        assertEquals("-1",CsvReportExporter.cell(-1));
        assertEquals("1.5",CsvReportExporter.cell(new java.math.BigDecimal("1.5")));
        assertEquals("",CsvReportExporter.cell(null));
    }
    @Test void byteLimitIsEnforcedBeforeBufferGrows() throws Exception {
        var bytes = new ExportBuffer(4); bytes.write(new byte[]{1,2,3,4});
        assertEquals(4,bytes.toByteArray().length);
        assertEquals(413,assertThrows(ExportException.class,() -> bytes.write(5)).status());
    }
    @Test void rollingLimitIsPerUserAndExpiresAtOneMinute() {
        AtomicLong clock = new AtomicLong(); var limiter = new ExportRateLimiter(clock::get);
        for (int i=0;i<10;i++) limiter.acquire(1L);
        assertEquals(429,assertThrows(ExportException.class,() -> limiter.acquire(1L)).status());
        limiter.acquire(2L);
        clock.set(TimeUnit.MINUTES.toNanos(1)-1);
        assertThrows(ExportException.class,() -> limiter.acquire(1L));
        clock.incrementAndGet(); limiter.acquire(1L);
    }
    @Test void filterParsingRejectsUnknownOrMalformedValues() {
        assertThrows(BadRequestException.class,() -> ExportFormat.parse("xlsx"));
        assertThrows(BadRequestException.class,() -> new ExportFilters(Map.of("from","2026-02-31")).date("from"));
        assertThrows(BadRequestException.class,() -> new ExportFilters(Map.of("sprintId","-1")).id("sprintId"));
        assertThrows(BadRequestException.class,() -> new ExportFilters(Map.of("userId","1")).allow("from"));
        assertThrows(BadRequestException.class,() -> new ExportFilters(Map.of("groupBy","other")).grouping());
        assertEquals("day",new ExportFilters(Map.of("groupBy","day")).grouping());
        assertEquals("task",new ExportFilters(Map.of()).grouping());
    }
    @Test void pdfHasHeaderFooterChartWidePageAndEscapedText() throws Exception {
        var doc = document("progress",List.of(
                chart("trend","Trend","Week start|Week end|Created|Completed",List.of(row("2026-12-01","2026-12-07",5,2)),Chart.TREND),
                table("wide","Wide table","A|B|C|D|E|F|G",List.of(row("<img src=\"http://invalid.local\">",1,2,3,4,5,6)))),List.of("Personal data notice"));
        var file = pdf().render(doc);
        assertEquals("application/pdf",file.contentType());
        try (var parsed = Loader.loadPDF(file.bytes())) {
            var stripper = new PDFTextStripper(); String text = stripper.getText(parsed);
            assertTrue(text.contains("Ünal's façade"),text);
            assertTrue(text.contains("Test User")); assertTrue(text.contains("Personal data notice"));
            assertTrue(text.replaceAll("\\s+", "").contains("invalid.local"),text); // escaped text, not an external image
            boolean landscape = false, image = false;
            for (int i=0;i<parsed.getNumberOfPages();i++) {
                var page = parsed.getPage(i); landscape |= page.getMediaBox().getWidth() > page.getMediaBox().getHeight();
                for (var key : page.getResources().getXObjectNames()) image |= page.getResources().getXObject(key) instanceof PDImageXObject;
                stripper.setStartPage(i+1); stripper.setEndPage(i+1);
                String pageText = stripper.getText(parsed).replaceAll("\\s+"," ");
                assertTrue(pageText.contains("Generated by Sprintory"),pageText);
                assertTrue(pageText.contains("Page "+(i+1)+" of "+parsed.getNumberOfPages()),pageText);
            }
            assertTrue(landscape); assertTrue(image);
        }
    }
    @Test void pdfTruncatesOnlyDetailsAcrossLists() throws Exception {
        List<List<Object>> values = new ArrayList<>();
        for (int i=0;i<1001;i++) values.add(row("entry-"+i));
        var doc = document("time",List.of(table("summary","Summary","Total",List.of(row(1001))),detail("entries","Entries","Entry",values)),List.of());
        var file = pdf().render(doc);
        try (var parsed = Loader.loadPDF(file.bytes())) {
            String text = new PDFTextStripper().getText(parsed);
            assertTrue(text.contains("1001")); assertTrue(text.contains("entry-999")); assertFalse(text.contains("entry-1000"));
            assertTrue(text.contains("List shortened to 1,000 rows."),text);
        }
    }
    @Test void interruptedBufferIsNotReportedAsTooLarge() {
        try {
            Thread.currentThread().interrupt();
            assertEquals(503, assertThrows(ExportException.class, () -> new ExportBuffer().write(1)).status());
        } finally { Thread.interrupted(); }
    }

    @Test void explicitFontOverrideAndBundledFontBothRender(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temp) throws Exception {
        var doc = document("velocity", List.of(table("velocity", "Velocity", "Name|Amount", List.of(row("Ünal's façade", 5)))), List.of());
        var override = temp.resolve("custom.ttf");
        try (var font = PdfReportExporter.class.getResourceAsStream("/fonts/DejaVuSans.ttf")) {
            assertNotNull(font, "Default font must be bundled in the application resources");
            java.nio.file.Files.copy(font, override);
        }
        for (String path : List.of("", override.toString())) {
            try (var parsed = Loader.loadPDF(new PdfReportExporter(path).render(doc).bytes())) {
                assertTrue(new PDFTextStripper().getText(parsed).contains("Ünal's façade"));
            }
        }
        assertThrows(IllegalStateException.class, () -> new PdfReportExporter(temp.resolve("missing.ttf").toString()).render(doc));
    }

    @Test void velocityCompletionDateUsesUtcRegardlessOfServerZone() {
        var original = java.util.TimeZone.getDefault();
        try {
            for (String zone : List.of("Pacific/Honolulu", "Pacific/Kiritimati")) {
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zone));
                var response = new team.sprintory_backend.sprint.dto.VelocityResponse(List.of(
                        new team.sprintory_backend.sprint.dto.VelocityResponse.SprintPoints(1L,"Sprint 1",29,13,java.time.Instant.parse("2026-12-10T00:15:00Z")),
                        new team.sprintory_backend.sprint.dto.VelocityResponse.SprintPoints(2L,"Sprint 2",29,13,java.time.Instant.parse("2026-12-10T23:45:00Z")),
                        new team.sprintory_backend.sprint.dto.VelocityResponse.SprintPoints(3L,"Sprint 3",29,13,null)),13.0,2);
                var rows = ReportTables.velocity(response).get(0).rows();
                assertEquals(java.time.LocalDate.of(2026,12,10), rows.get(0).get(3));
                assertEquals(java.time.LocalDate.of(2026,12,10), rows.get(1).get(3));
                assertNull(rows.get(2).get(3));
            }
        } finally { java.util.TimeZone.setDefault(original); }
    }
}
