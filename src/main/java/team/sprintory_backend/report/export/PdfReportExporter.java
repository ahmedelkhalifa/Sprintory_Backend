package team.sprintory_backend.report.export;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class PdfReportExporter implements ReportExporter {
    private static final int DETAIL_LIMIT = 1000;
    private final File font;
    private final SpringTemplateEngine engine;
    public PdfReportExporter(@Value("${app.reports.export.font:/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf}") String fontPath) {
        font = new File(fontPath);
        // Separate XML-mode template engine for valid XHTML and escaping; never render user HTML.
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/"); resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.XML); resolver.setCharacterEncoding("UTF-8");
        engine = new SpringTemplateEngine(); engine.setTemplateResolver(resolver);
    }
    public record PdfTable(String title, List<String> headers, List<List<String>> rows, boolean wide, List<String> images) {}
    @Override public ExportFile render(ExportDocument doc) throws IOException {
        if (!font.isFile()) throw new IllegalStateException("Report PDF font is missing; configure app.reports.export.font.");
        List<PdfTable> tables = new ArrayList<>();
        int remaining = DETAIL_LIMIT; boolean shortened = false;
        long chars = 0;
        long imageChars = 0;
        for (var table : doc.tables()) {
            int n = table.rows().size();
            if (table.detail()) {
                n = Math.min(n, remaining); remaining -= n; shortened |= n < table.rows().size();
            }
            var values = new ArrayList<List<String>>();
            for (var row : table.rows().subList(0,n)) {
                if (Thread.currentThread().isInterrupted()) throw ExportException.tooLarge();
                var text = row.stream().map(PdfReportExporter::text).toList();
                for (String cell : text) chars += cell.length() + 1L;
                // Bound layout input as well as serialized PDF bytes; do not silently drop summary data.
                if (chars > 5L * 1024 * 1024) throw ExportException.tooLarge();
                values.add(text);
            }
            List<String> images = ReportCharts.images(table);
            for (String image : images) imageChars += image.length();
            if (imageChars > 12L * 1024 * 1024) throw ExportException.tooLarge();
            tables.add(new PdfTable(table.title(), table.headers(), values, table.headers().size() >= 7, images));
        }
        List<String> notices = new ArrayList<>(doc.notices());
        if (shortened) notices.add("List shortened to 1,000 rows. Export CSV for the full list.");
        var ctx = new Context(Locale.ROOT);
        ctx.setVariable("title", text(doc.reportName()));
        ctx.setVariable("metadata", doc.metadata().stream().filter(row -> !row.get(0).equals("Notice")).map(row -> row.stream().map(PdfReportExporter::text).toList()).toList());
        ctx.setVariable("notices", notices.stream().distinct().map(PdfReportExporter::text).toList());
        ctx.setVariable("tables", tables);
        String html = engine.process("report-export", ctx);
        var buffer = new ExportBuffer();
        var builder = new PdfRendererBuilder();
        builder.useFont(font, "ReportSans");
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
