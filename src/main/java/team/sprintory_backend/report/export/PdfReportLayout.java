package team.sprintory_backend.report.export;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** PDF-only presentation: no authorization, report queries or CSV schema changes. */
public final class PdfReportLayout {
    private PdfReportLayout() {}
    public record Metric(String label, String value, String tone) {}
    public record Field(String label, String value) {}
    public record Bar(int percent, String label) {}
    public record ProgressStatus(String label, String tasks, String points, String tone) {
        public String description() { return tasks + (tasks.equals("1") ? " task" : " tasks") + " · " + points + " pts"; }
    }
    public record ProgressSummary(String completed, String tasks, String points, int percent, String basis,
                                  String unestimated, List<ProgressStatus> statuses) {}

    // Match frontend utils/format.js and utils/workload.js. CSV and filename dates are untouched.
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.US);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM", Locale.UK);
    private static final Set<String> DATE_COLUMNS = Set.of("Date", "From", "To", "Target date", "Start", "End",
            "Ended on", "Completed on", "Week start", "Week end", "Highest week start", "Highest week end");

    static String generatedAt(ExportDocument doc) {
        return doc.generatedAt().format(DateTimeFormatter.ofPattern("MMM d, uuuu 'at' HH:mm XXX", Locale.US))
                + " (" + doc.generatedAt().getZone().getId() + ")";
    }

    static String dateLabel(Object value) { return dateLabel(value, DATE); }
    static String shortDate(Object value) { return dateLabel(value, SHORT_DATE); }
    private static String dateLabel(Object value, DateTimeFormatter formatter) {
        if (value == null) return "—";
        try {
            LocalDate date = value instanceof LocalDate d ? d : LocalDate.parse(value.toString());
            return date.format(formatter);
        } catch (java.time.DateTimeException e) { return PdfReportExporter.text(value); }
    }

    // Only format dates in semantic columns or metric rows, never task titles, notes, search text or names.
    static String displayCell(ExportDocument.Table table, List<Object> row, int i) {
        String header = table.headers().get(i);
        if (i == 1 && header.equals("Value") && !row.isEmpty()
                && Set.of("sprint", "summary").contains(table.key()) && row.get(0) instanceof String key) {
            header = key;
        }
        return display(row.get(i), header);
    }

    static List<List<Field>> filters(ExportDocument doc) {
        var fields = doc.filters().entrySet().stream()
                .map(e -> new Field(PdfReportExporter.text(e.getKey()), display(e.getValue(), e.getKey())))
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

    /** Same information and order as ProgressView.jsx: completion, three statuses, then breakdowns. */
    static ProgressSummary progressSummary(ExportDocument doc) {
        if (!doc.reportName().equals("Progress")) return null;
        var summary = find(doc, "summary");
        if (summary == null || !summary.headers().equals(List.of("Metric", "Value"))) return null;
        // Only replace the generic table when every field of its known schema is represented.
        var names = Set.of("Total tasks", "Done tasks", "In progress tasks", "To do tasks", "Total points", "Done points",
                "In progress points", "To do points", "Unestimated tasks", "Completion basis", "Completion (%)");
        if (summary.rows().size() != names.size() || !summary.rows().stream().map(r -> r.get(0)).collect(java.util.stream.Collectors.toSet()).equals(names)) return null;
        var percent = overallProgress(doc);
        Object basis = value(summary, "Completion basis", 1);
        if (percent == null || basis == null || !Set.of("POINTS", "TASKS").contains(basis.toString())) return null;
        boolean points = basis.toString().equals("POINTS");
        String totalTasks = ratio(value(summary, "Done tasks", 1), value(summary, "Total tasks", 1));
        String totalPoints = ratio(value(summary, "Done points", 1), value(summary, "Total points", 1));
        if (totalTasks == null || totalPoints == null || value(summary, "Unestimated tasks", 1) == null) return null;
        var statuses = List.of(
                status(summary, "Done", "success"), status(summary, "In progress", "primary"), status(summary, "To do", "neutral"));
        if (statuses.stream().anyMatch(x -> x.tasks().equals("—") || x.points().equals("—"))) return null;
        String completed = (points ? totalPoints + " points" : totalTasks + " tasks") + " (" + percent.percent() + "%)";
        return new ProgressSummary(completed, totalTasks + " tasks", totalPoints + " points", percent.percent(), points ? "Points" : "Tasks",
                PdfReportExporter.text(value(summary, "Unestimated tasks", 1)), statuses);
    }

    private static ProgressStatus status(ExportDocument.Table summary, String label, String tone) {
        return new ProgressStatus(label, PdfReportExporter.text(value(summary, label + " tasks", 1)),
                PdfReportExporter.text(value(summary, label + " points", 1)), tone);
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
            case "Progress" -> progressSummary(doc) != null ? List.of("summary", "by-type", "by-priority", "by-assignee", "risks", "milestones", "trend") : List.of("trend", "summary", "risks");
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
        if (bars) return List.of(34, 33, 33); // PDF breakdown: label, counts, progress
        // Widths total 100. Give names, task titles and peak dates room rather than equal-width columns.
        var h = table.headers();
        if (h.equals(List.of("Date", "Task key", "Title", "Person", "Minutes", "Hours", "Note"))) return List.of(13, 9, 21, 17, 7, 7, 26);
        if (h.equals(List.of("Task key", "Title", "Points", "Assignee", "Deleted"))) return List.of(13, 42, 10, 25, 10);
        if (table.key().equals("weeks") && h.size() == 9) return List.of(6, 16, 12, 12, 8, 8, 8, 12, 18);
        if (table.key().equals("people") && h.size() == 8) return List.of(20, 10, 12, 12, 9, 11, 11, 15);
        if (table.key().equals("milestones") && h.size() == 9) return List.of(24, 11, 12, 8, 8, 9, 9, 8, 11);
        if (h.equals(List.of("Metric", "Value"))) return List.of(37, 63);
        if (h.equals(List.of("Task key", "Title", "Minutes", "Hours"))) return List.of(15, 55, 15, 15);
        return List.of(); // renderer uses equal widths for all other schemas
    }

    static String display(Object value, String header) {
        if (value instanceof Boolean b) return b ? "Yes" : "No";
        if (value != null && DATE_COLUMNS.contains(header)) return dateLabel(value);
        if (value instanceof String text) {
            // Some report DTO enum fields are strings. Only translate known semantic fields.
            if (header.equals("Unit")) return switch (text) { case "POINTS" -> "Story points"; case "TASKS" -> "Tasks"; default -> PdfReportExporter.text(text); };
            if (header.equals("Days")) return switch (text) { case "WORKING" -> "Working days only"; case "CALENDAR" -> "Calendar days"; default -> PdfReportExporter.text(text); };
            if (Set.of("Level", "Status", "Sprint status", "Goal achieved", "Completion basis", "Basis", "Scope", "Priority", "Type", "Group by").contains(header)
                    && text.matches("[A-Z]+(?:_[A-Z]+)*")) return readableEnum(text);
        }
        if (header.equals("Peak dates") && value instanceof String dates) return compactDates(dates);
        // Enum labels are presentation only; never rewrite arbitrary user-entered strings.
        if (value instanceof Enum<?> e) {
            return readableEnum(e.name());
        }
        return PdfReportExporter.text(value);
    }

    private static String readableEnum(String value) {
        String s = value.replace('_', ' ').toLowerCase(Locale.ROOT);
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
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
    private static String range(LocalDate start, LocalDate end) { if (start.equals(end)) return dateLabel(start);
        if (start.getYear() == end.getYear() && start.getMonth() == end.getMonth())
            return start.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) + "–" + end.getDayOfMonth() + ", " + end.getYear();
        if (start.getYear() == end.getYear())
            return start.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) + " – " + dateLabel(end);
        return dateLabel(start) + " – " + dateLabel(end); }
}
