package team.sprintory_backend.report.export;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class PdfReportExporter implements ReportExporter {
    private static final int DETAIL_LIMIT = 1000;
    private final Resource font;
    private final SpringTemplateEngine engine;
    public PdfReportExporter(@Value("${app.reports.export.font:}") String fontPath) {
        font = fontPath == null || fontPath.isBlank()
                ? new ClassPathResource("fonts/DejaVuSans.ttf")
                : new FileSystemResource(fontPath);
        // Separate XML-mode template engine for valid XHTML and escaping; never render user HTML.
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/"); resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.XML); resolver.setCharacterEncoding("UTF-8");
        engine = new SpringTemplateEngine(); engine.setTemplateResolver(resolver);
    }
    public record PdfTable(String title, List<String> headers, List<List<String>> rows,
                           List<Integer> widths, List<PdfReportLayout.Bar> bars, List<String> images) {
        public boolean hasBars() { return !bars.isEmpty(); }
    }
    @Override public ExportFile render(ExportDocument doc) throws IOException {
        if (!font.isReadable()) throw new IllegalStateException("Report PDF font is missing or unreadable; check REPORT_EXPORT_FONT.");
        byte[] fontBytes;
        try (var stream = font.getInputStream()) { fontBytes = stream.readAllBytes(); }
        List<PdfTable> tables = new ArrayList<>();
        var progressSummary = PdfReportLayout.progressSummary(doc);
        int remaining = DETAIL_LIMIT; boolean shortened = false;
        long chars = 0;
        long imageChars = 0;
        for (var table : PdfReportLayout.orderedTables(doc)) {
            // Its complete known schema is represented by the frontend-style summary block.
            if (progressSummary != null && table.key().equals("summary")) continue;
            int n = table.rows().size();
            if (table.detail()) {
                n = Math.min(n, remaining); remaining -= n; shortened |= n < table.rows().size();
            }
            var values = new ArrayList<List<String>>();
            for (var row : table.rows().subList(0,n)) {
                if (Thread.currentThread().isInterrupted()) throw ExportException.timedOut();
                var text = new ArrayList<String>(row.size());
                for (int i = 0; i < row.size(); i++) text.add(PdfReportLayout.displayCell(table, row, i));
                for (String cell : text) chars += cell.length() + 1L;
                // Bound layout input as well as serialized PDF bytes; do not silently drop summary data.
                if (chars > 5L * 1024 * 1024) throw ExportException.tooLarge();
                values.add(text);
            }
            List<String> images = ReportCharts.pdfImages(doc, table);
            for (String image : images) imageChars += image.length();
            if (imageChars > 12L * 1024 * 1024) throw ExportException.tooLarge();
            boolean bars = PdfReportLayout.progressBars(doc, table) && n > 0;
            var barValues = bars ? table.rows().subList(0, n).stream().map(PdfReportLayout::bar).toList() : List.<PdfReportLayout.Bar>of();
            tables.add(new PdfTable(table.title(), table.headers(), values, PdfReportLayout.widths(table, bars), barValues, images));
        }
        List<String> notices = new ArrayList<>(doc.notices());
        if (progressSummary != null) notices.removeIf(n -> n.equals("Unestimated tasks: " + progressSummary.unestimated()));
        if (shortened) notices.add("List shortened to 1,000 rows. Export CSV for the full list.");
        var ctx = new Context(Locale.ROOT);
        ctx.setVariable("title", text(doc.reportName()));
        ctx.setVariable("project", text(doc.projectName()));
        ctx.setVariable("projectKey", text(doc.projectKey()));
        ctx.setVariable("exporter", text(doc.exporter()));
        ctx.setVariable("generatedAt", text(PdfReportLayout.generatedAt(doc)));
        ctx.setVariable("filterRows", PdfReportLayout.filters(doc));
        ctx.setVariable("progressSummary", progressSummary);
        ctx.setVariable("metrics", progressSummary == null ? PdfReportLayout.metrics(doc) : List.of());
        ctx.setVariable("overallProgress", progressSummary == null ? PdfReportLayout.overallProgress(doc) : null);
        ctx.setVariable("pageSize", PdfReportLayout.landscape(doc) ? "@page { size: A4 landscape; }" : "@page { size: A4 portrait; }");
        ctx.setVariable("notices", notices.stream().distinct().map(PdfReportExporter::text).toList());
        ctx.setVariable("tables", tables);
        String html = engine.process("report-export", ctx);
        var buffer = new ExportBuffer();
        var builder = new PdfRendererBuilder();
        // A fresh stream per request works both in an exploded classpath and inside the executable JAR.
        builder.useFont(() -> new ByteArrayInputStream(fontBytes), "ReportSans");
        builder.withHtmlContent(html, null); builder.toStream(buffer);
        // All image URIs are generated PNG data URIs. User-provided values only enter escaped text.
        builder.run();
        return new ExportFile(buffer.toByteArray(), "application/pdf", doc.filename("pdf"));
    }
    static String text(Object value) {
        if (value == null) return "—";
        String text = value instanceof BigDecimal decimal ? decimal.toPlainString() : value.toString();
        // XML 1.0 disallows control characters except tab/LF/CR and unpaired surrogates.
        var out = new StringBuilder();
        text.codePoints().filter(c -> c == 9 || c == 10 || c == 13 || (c >= 32 && c <= 0xd7ff) || (c >= 0xe000 && c <= 0xfffd) || (c >= 0x10000 && c <= 0x10ffff)).forEach(out::appendCodePoint);
        return out.toString();
    }
}
