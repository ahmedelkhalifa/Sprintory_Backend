package team.sprintory_backend.report.export;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Renderer-neutral representation of authorized report data, never entities or client-supplied HTML. */
public record ExportDocument(long projectId, String projectKey, String projectName, String report,
                             String reportName, ZonedDateTime generatedAt, String exporter,
                             Map<String, String> filters, List<String> notices, List<Table> tables) {
    public record Table(String key, String title, List<String> headers, List<List<Object>> rows,
                        boolean detail, Chart chart) {}
    public enum Chart { TREND, BURNDOWN, VELOCITY, WORKLOAD }

    public static List<Object> row(Object... values) { return Arrays.asList(values); }
    public static Table table(String key, String title, String headers, List<List<Object>> rows) {
        return new Table(key, title, List.of(headers.split("\\|")), rows, false, null);
    }
    public static Table detail(String key, String title, String headers, List<List<Object>> rows) {
        return new Table(key, title, List.of(headers.split("\\|")), rows, true, null);
    }
    public static Table chart(String key, String title, String headers, List<List<Object>> rows, Chart chart) {
        return new Table(key, title, List.of(headers.split("\\|")), rows, false, chart);
    }
    public List<List<Object>> metadata() {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(row("Project", projectName)); rows.add(row("Project key", projectKey));
        rows.add(row("Report", reportName)); rows.add(row("Generated at", generatedAt));
        rows.add(row("Exported by", exporter));
        filters.forEach((key, value) -> rows.add(row(key, value)));
        notices.forEach(notice -> rows.add(row("Notice", notice)));
        return rows;
    }
    public String filename(String extension) {
        return (projectKey + "_" + report + "_" + generatedAt.toLocalDate()).replaceAll("[^A-Za-z0-9_-]", "_") + "." + extension;
    }
    public static Map<String,String> filters(Object... pairs) {
        Map<String,String> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            if (pairs[i+1] != null && !pairs[i+1].toString().isBlank())
                result.put(pairs[i].toString(), pairs[i+1].toString());
        }
        return result;
    }
}
