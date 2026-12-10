package team.sprintory_backend.report.export;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Component
public class CsvReportExporter implements ReportExporter {
    @Override public ExportFile render(ExportDocument doc) throws IOException {
        var buffer = new ExportBuffer();
        if (doc.tables().size() == 1) {
            var table = doc.tables().get(0);
            // Single-table CSV has its own metadata columns, so the first row is still a header.
            var headers = new ArrayList<String>();
            var metadata = new ArrayList<Object>();
            for (var pair : doc.metadata()) {
                if (!pair.get(0).equals("Notice")) {
                    headers.add(pair.get(0).toString()); metadata.add(pair.get(1));
                }
            }
            headers.add("Notices"); metadata.add(String.join("; ", doc.notices()));
            headers.addAll(table.headers());
            var printer = printer(buffer);
            printer.printRecord(headers);
            for (var row : table.rows()) {
                var values = new ArrayList<>(metadata); values.addAll(row);
                print(printer, values);
            }
            if (table.rows().isEmpty()) {
                var values = new ArrayList<>(metadata);
                for (String ignored : table.headers()) values.add(null);
                print(printer, values);
            }
            printer.flush();
            return new ExportFile(buffer.toByteArray(), "text/csv;charset=UTF-8", doc.filename("csv"));
        }
        try (var zip = new ZipOutputStream(buffer, StandardCharsets.UTF_8)) {
            writeEntry(zip, "info.csv", List.of("Field", "Value"), doc.metadata());
            for (var table : doc.tables()) writeEntry(zip, table.key() + ".csv", table.headers(), table.rows());
        }
        return new ExportFile(buffer.toByteArray(), "application/zip", doc.filename("zip"));
    }
    private static CSVPrinter printer(OutputStream output) throws IOException {
        var writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
        writer.write('\ufeff');
        return new CSVPrinter(writer, CSVFormat.DEFAULT);
    }
    private static void writeEntry(ZipOutputStream zip, String filename, List<String> headers, List<List<Object>> rows) throws IOException {
        zip.putNextEntry(new ZipEntry(filename));
        // Flush the writer, don't close it (closing it would close the enclosing ZIP).
        var printer = printer(zip);
        printer.printRecord(headers);
        for (var row : rows) print(printer, row);
        printer.flush(); zip.closeEntry();
    }
    private static void print(CSVPrinter printer, List<Object> row) throws IOException {
        if (Thread.currentThread().isInterrupted()) throw ExportException.timedOut();
        printer.printRecord(row.stream().map(CsvReportExporter::cell).toList());
    }
    static String cell(Object value) {
        if (value == null) return "";
        if (value instanceof BigDecimal decimal) return decimal.toPlainString();
        String text = value.toString();
        if (value instanceof CharSequence && !text.isEmpty()) {
            String trimmed = text.stripLeading();
            // Also protect leading whitespace/control characters and fullwidth formula prefixes.
            if ("\t\r\n".indexOf(text.charAt(0)) >= 0 || (!trimmed.isEmpty() && "=+-@＝＋－＠".indexOf(trimmed.charAt(0)) >= 0))
                return "'" + text;
        }
        return text;
    }
}
