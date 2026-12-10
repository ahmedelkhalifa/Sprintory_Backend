package team.sprintory_backend.report.export;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** PDF-only presentation: no authorization, report queries or CSV schema changes. */
public final class PdfReportLayout {
    private PdfReportLayout() {}
    public record Metric(String label, String value, String tone) {}
    public record Field(String label, String value) {}
    public record Bar(int percent, String label) {}

    static String generatedAt(ExportDocument doc) {
        return doc.generatedAt().format(DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss XXX", Locale.ROOT))
                + " (" + doc.generatedAt().getZone().getId() + ")";
    }

    static List<List<Field>> filters(ExportDocument doc) {
        var fields = doc.filters().entrySet().stream()
                .map(e -> new Field(PdfReportExporter.text(e.getKey()), PdfReportExporter.text(e.getValue())))
                .toList();
        var rows = new ArrayList<List<Field>>();
        for (int i = 0; i < fields.size(); i += 2) rows.add(fields.subList(i, Math.min(i + 2, fields.size())));
        return rows;
    }

    static List<Metric> metrics(ExportDocument doc) {
        var result = new ArrayList<Metric>();
        var summary = find(doc, "summary");
        switch (doc.reportName()) {
            case "Progress" -> {
                metric(result, "Overall completion", value(summary, "Completion (%)", 1), "%", "primary");
                metric(result, "Completed tasks", ratio(value(summary, "Done tasks", 1), value(summary, "Total tasks", 1)), "", "success");
                metric(result, "Completed points", ratio(value(summary, "Done points", 1), value(summary, "Total points", 1)), "", "primary");
                metric(result, "In progress", value(summary, "In progress tasks", 1), " tasks", "neutral");
            }
            case "Sprint" -> {
                metric(result, "Committed points", value(summary, "Committed", 2), "", "neutral");
                metric(result, "Completed points", value(summary, "Completed", 2), "", "success");
                metric(result, "Carried over", value(summary, "Carried over", 2), " pts", "neutral");
                metric(result, "Tasks completed", value(find(doc, "sprint"), "Completion tasks (%)", 1), "%", "primary");
            }
            case "Burndown" -> {
                metric(result, "Committed", value(summary, "Committed", 1), "", "neutral");
                metric(result, "Current scope", value(summary, "Current scope", 1), "", "neutral");
                metric(result, "Done", value(summary, "Done", 1), "", "success");
                metric(result, "Remaining", value(summary, "Remaining", 1), "", "primary");
                metric(result, "Days left", value(summary, "Days left", 1), "", "neutral");
            }
            case "Velocity" -> {
                var velocity = find(doc, "velocity");
                if (velocity != null && !velocity.rows().isEmpty() && velocity.headers().size() == 6) {
                    var first = velocity.rows().get(0);
                    var last = velocity.rows().get(velocity.rows().size() - 1);
                    metric(result, "Average velocity", first.get(4), " pts", "primary");
                    if (last.get(0) != null) metric(result, "Last sprint completed", last.get(2), " pts", "success");
                    metric(result, "Sprints shown", velocity.rows().stream().filter(r -> r.get(0) != null).count(), "", "neutral");
                }
            }
            case "Time" -> {
                if (summary != null && summary.headers().equals(List.of("Entries", "Total minutes", "Total hours")) && !summary.rows().isEmpty()) {
                    var row = summary.rows().get(0);
                    metric(result, "Logged hours", row.get(2), " h", "primary");
                    metric(result, "Total minutes", row.get(1), "", "neutral");
                    metric(result, "Time entries", row.get(0), "", "neutral");
                }
            }
            case "Workload history" -> {
                if (summary != null && summary.headers().equals(List.of("Scope", "Overallocated people")) && !summary.rows().isEmpty()) {
                    metric(result, "People overallocated", summary.rows().get(0).get(1), "", "neutral");
                    var people = find(doc, "people");
                    if (people != null) metric(result, "People shown", people.rows().size(), "", "primary");
                }
            }
            default -> { }
        }
        return result;
    }

    static Bar overallProgress(ExportDocument doc) {
        if (!doc.reportName().equals("Progress")) return null;
        var summary = find(doc, "summary");
        Object percent = value(summary, "Completion (%)", 1);
        if (!(percent instanceof Number n)) return null;
        int pct = Math.max(0, Math.min(100, n.intValue()));
        Object basis = value(summary, "Completion basis", 1);
        return new Bar(pct, pct + "%" + (basis == null ? "" : " by " + basis.toString().toLowerCase(Locale.ROOT)));
    }

    private static void metric(List<Metric> result, String label, Object value, String suffix, String tone) {
        if (value != null) result.add(new Metric(label, PdfReportExporter.text(value) + suffix, tone));
    }
    private static String ratio(Object done, Object total) {
        return done == null || total == null ? null : done + " / " + total;
    }
    private static ExportDocument.Table find(ExportDocument doc, String key) {
        return doc.tables().stream().filter(t -> t.key().equals(key)).findFirst().orElse(null);
    }
    private static Object value(ExportDocument.Table table, String label, int column) {
        if (table == null) return null;
        for (var row : table.rows()) if (row.size() > column && label.equals(row.get(0))) return row.get(column);
        return null;
    }

    // Keep each chart adjacent to its numerical table. Other sections retain their original order.
    static List<ExportDocument.Table> orderedTables(ExportDocument doc) {
        List<String> first = switch (doc.reportName()) {
            case "Progress" -> List.of("trend", "summary", "risks");
            case "Sprint" -> List.of("summary", "sprint");
            case "Burndown" -> List.of("series", "summary");
            case "Time" -> List.of("by-user", "by-day", "summary");
            default -> List.of();
        };
        var result = new ArrayList<ExportDocument.Table>();
        for (String key : first) { var table = find(doc, key); if (table != null) result.add(table); }
        for (var table : doc.tables()) if (!first.contains(table.key())) result.add(table);
        return result;
    }

    static boolean landscape(ExportDocument doc) {
        // Empty wide sections must not cause blank pages; orientation is uniform for each report.
        return doc.tables().stream().anyMatch(t -> t.headers().size() >= 7 && !t.rows().isEmpty());
    }

    static boolean progressBars(ExportDocument doc, ExportDocument.Table table) {
        return doc.reportName().equals("Progress") && List.of("by-type", "by-priority", "by-assignee").contains(table.key())
                && table.headers().size() == 5;
    }
    static Bar bar(List<Object> row) {
        // Match ProgressView.jsx: points when estimated, otherwise task count.
        if (row.size() < 5) return new Bar(0, "—");
        boolean points = row.get(3) instanceof Number n && n.doubleValue() > 0;
        int totalIndex = points ? 3 : 1;
        if (!(row.get(totalIndex) instanceof Number total) || !(row.get(totalIndex + 1) instanceof Number done) || total.doubleValue() <= 0)
            return new Bar(0, "—");
        int pct = (int) Math.max(0, Math.min(100, Math.round(100.0 * done.doubleValue() / total.doubleValue())));
        return new Bar(pct, pct + (points ? "% pts" : "% tasks"));
    }

    static List<Integer> widths(ExportDocument.Table table, boolean bars) {
        if (bars) return List.of(27, 11, 11, 13, 13, 25);
        // Widths total 100. Give names, task titles and peak dates room rather than equal-width columns.
        var h = table.headers();
        if (h.equals(List.of("Date", "Task key", "Title", "Person", "Minutes", "Hours", "Note"))) return List.of(11, 10, 23, 17, 8, 8, 23);
        if (h.equals(List.of("Task key", "Title", "Points", "Assignee", "Deleted"))) return List.of(13, 42, 10, 25, 10);
        if (table.key().equals("weeks") && h.size() == 9) return List.of(6, 16, 11, 11, 9, 9, 8, 12, 18);
        if (table.key().equals("people") && h.size() == 8) return List.of(20, 10, 12, 12, 9, 11, 11, 15);
        if (table.key().equals("milestones") && h.size() == 9) return List.of(24, 11, 12, 8, 8, 9, 9, 8, 11);
        if (h.equals(List.of("Metric", "Value"))) return List.of(37, 63);
        if (h.equals(List.of("Task key", "Title", "Minutes", "Hours"))) return List.of(15, 55, 15, 15);
        return List.of(); // renderer uses equal widths for all other schemas
    }

    static String display(Object value, String header) {
        if (value instanceof Boolean b) return b ? "Yes" : "No";
        if (header.equals("Peak dates") && value instanceof String dates) return compactDates(dates);
        // Enum labels are presentation only; never rewrite arbitrary user-entered strings.
        if (value instanceof Enum<?> e) {
            String s = e.name().replace('_', ' ').toLowerCase(Locale.ROOT);
            return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
        }
        return PdfReportExporter.text(value);
    }

    /** Compress consecutive dates losslessly, without dropping any date or reordering the source. */
    static String compactDates(String dates) {
        if (dates.isBlank()) return dates;
        try {
            var parsed = java.util.Arrays.stream(dates.split("; ")).map(LocalDate::parse).toList();
            var ranges = new ArrayList<String>();
            LocalDate start = parsed.get(0), end = start;
            for (int i = 1; i < parsed.size(); i++) {
                var next = parsed.get(i);
                if (next.equals(end.plusDays(1))) end = next;
                else { ranges.add(range(start, end)); start = end = next; }
            }
            ranges.add(range(start, end));
            return String.join("; ", ranges);
        } catch (java.time.DateTimeException e) { return PdfReportExporter.text(dates); }
    }
    private static String range(LocalDate start, LocalDate end) { return start.equals(end) ? start.toString() : start + " to " + end; }
}
