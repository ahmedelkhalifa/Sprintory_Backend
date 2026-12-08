package team.sprintory_backend.report.services;

import team.sprintory_backend.milestone.dto.MilestoneProgress;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.report.dto.DayCount;
import team.sprintory_backend.report.dto.ProgressGroupRow;
import team.sprintory_backend.report.dto.ProgressReportResponse.AssigneeRow;
import team.sprintory_backend.report.dto.ProgressReportResponse.PriorityRow;
import team.sprintory_backend.report.dto.ProgressReportResponse.Summary;
import team.sprintory_backend.report.dto.ProgressReportResponse.TrendWeek;
import team.sprintory_backend.report.dto.ProgressReportResponse.TypeRow;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Progress report's arithmetic (docs/reports-docs.md §3, §4): plain functions over rows the
 * repository already added up, so the rules are tested without Spring or a database.
 */
public final class ProgressReportCalculator {

    private ProgressReportCalculator() {
    }

    /** Whole percent, rounded half up (20 of 26 = 77); null when {@code whole} is 0. */
    public static Integer percent(long part, long whole) {
        return whole == 0 ? null : (int) Math.round(part * 100.0 / whole);
    }

    public static Summary summary(List<ProgressGroupRow> rows) {
        Map<BoardColumnCategory, Tally> byCategory = new EnumMap<>(BoardColumnCategory.class);
        long unestimated = 0;
        for (ProgressGroupRow row : rows) {
            byCategory.computeIfAbsent(row.category(), category -> new Tally()).add(row);
            unestimated += row.unestimated();
        }
        Tally done = byCategory.getOrDefault(BoardColumnCategory.DONE, new Tally());
        Tally inProgress = byCategory.getOrDefault(BoardColumnCategory.IN_PROGRESS, new Tally());
        Tally todo = byCategory.getOrDefault(BoardColumnCategory.TODO, new Tally());
        long totalTasks = done.tasks + inProgress.tasks + todo.tasks;
        long totalPoints = done.points + inProgress.points + todo.points;
        // Points as soon as any task has some, as milestone progress does.
        MilestoneProgress.Basis basis = totalPoints > 0 ? MilestoneProgress.Basis.POINTS : MilestoneProgress.Basis.TASKS;
        Integer percent = basis == MilestoneProgress.Basis.POINTS
                ? percent(done.points, totalPoints) : percent(done.tasks, totalTasks);
        return new Summary(totalTasks, done.tasks, inProgress.tasks, todo.tasks,
                totalPoints, done.points, inProgress.points, todo.points, unestimated, basis, percent);
    }

    /** One row per type that has tasks, in the order STORY, TASK, BUG. */
    public static List<TypeRow> byType(List<ProgressGroupRow> rows) {
        Map<TaskType, Tally> tallies = new EnumMap<>(TaskType.class);
        rows.forEach(row -> tallies.computeIfAbsent(row.type(), type -> new Tally()).add(row));
        List<TypeRow> result = new ArrayList<>();
        tallies.forEach((type, t) -> result.add(new TypeRow(type, t.tasks, t.doneTasks, t.points, t.donePoints)));
        return result;
    }

    /** One row per priority that has tasks, from HIGHEST to LOWEST. */
    public static List<PriorityRow> byPriority(List<ProgressGroupRow> rows) {
        Map<TaskPriority, Tally> tallies = new EnumMap<>(TaskPriority.class);
        rows.forEach(row -> tallies.computeIfAbsent(row.priority(), priority -> new Tally()).add(row));
        List<PriorityRow> result = new ArrayList<>();
        tallies.forEach((priority, t) ->
                result.add(new PriorityRow(priority, t.tasks, t.doneTasks, t.points, t.donePoints)));
        return result;
    }

    /** One row per assignee that has tasks, by name ignoring case; "Unassigned" last. */
    public static List<AssigneeRow> byAssignee(List<ProgressGroupRow> rows) {
        Map<Long, Tally> tallies = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        for (ProgressGroupRow row : rows) {
            tallies.computeIfAbsent(row.assigneeId(), id -> new Tally()).add(row);
            names.put(row.assigneeId(), row.assigneeId() == null ? "Unassigned" : row.assigneeName());
        }
        List<AssigneeRow> result = new ArrayList<>();
        tallies.forEach((id, t) ->
                result.add(new AssigneeRow(id, names.get(id), t.tasks, t.doneTasks, t.points, t.donePoints)));
        result.sort(Comparator.comparing((AssigneeRow row) -> row.userId() == null)
                .thenComparing(AssigneeRow::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(AssigneeRow::userId, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    /**
     * One entry per Monday-to-Sunday week of [{@code from}, {@code to}], the first and last
     * clipped to the range; weeks with nothing in them are zeros.
     */
    public static List<TrendWeek> trend(List<DayCount> created, List<DayCount> completed,
                                        LocalDate from, LocalDate to) {
        Map<LocalDate, Long> createdByDay = byDay(created);
        Map<LocalDate, Long> completedByDay = byDay(completed);
        List<TrendWeek> weeks = new ArrayList<>();
        for (LocalDate start = from; !start.isAfter(to); ) {
            LocalDate sunday = start.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
            LocalDate end = sunday.isAfter(to) ? to : sunday;
            long createdSum = 0, completedSum = 0;
            for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
                createdSum += createdByDay.getOrDefault(day, 0L);
                completedSum += completedByDay.getOrDefault(day, 0L);
            }
            weeks.add(new TrendWeek(start, end, createdSum, completedSum));
            start = end.plusDays(1);
        }
        return weeks;
    }

    private static Map<LocalDate, Long> byDay(List<DayCount> counts) {
        Map<LocalDate, Long> result = new HashMap<>();
        counts.forEach(count -> result.put(count.day(), count.count()));
        return result;
    }

    /** Tasks and points of some rows, and how many of them are done. */
    private static final class Tally {
        long tasks, doneTasks, points, donePoints;

        void add(ProgressGroupRow row) {
            tasks += row.tasks();
            points += row.points();
            if (row.category() == BoardColumnCategory.DONE) {
                doneTasks += row.tasks();
                donePoints += row.points();
            }
        }
    }
}
