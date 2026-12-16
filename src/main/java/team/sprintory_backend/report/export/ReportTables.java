package team.sprintory_backend.report.export;

import team.sprintory_backend.common.dto.UserRef;
import team.sprintory_backend.report.dto.*;
import team.sprintory_backend.sprint.dto.*;
import team.sprintory_backend.timelog.dto.TimeReportResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import static team.sprintory_backend.report.export.ExportDocument.*;

/** Explicit adapters: only the authorized report DTO fields, not database entities or new calculations. */
final class ReportTables {
    private ReportTables() {}
    private static <T> List<List<Object>> rows(List<T> values, Function<T,List<Object>> fn) {
        return values == null ? List.of() : values.stream().map(fn).toList();
    }
    private static String name(UserRef person) { return person == null ? null : person.name(); }
    private static BigDecimal hours(long minutes) {
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 4, RoundingMode.HALF_UP).stripTrailingZeros();
    }
    static List<Table> progress(ProgressReportResponse r) {
        var s = r.summary(); var risk = r.risks();
        return List.of(
            table("summary", "Summary", "Metric|Value", List.of(
                row("Total tasks", s.totalTasks()), row("Done tasks", s.doneTasks()), row("In progress tasks", s.inProgressTasks()), row("To do tasks", s.todoTasks()),
                row("Total points", s.totalPoints()), row("Done points", s.donePoints()), row("In progress points", s.inProgressPoints()), row("To do points", s.todoPoints()),
                row("Unestimated tasks", s.unestimatedTasks()), row("Completion basis", s.percentBasis()), row("Completion (%)", s.percentComplete()))),
            table("by-type", "By type", "Type|Total tasks|Done tasks|Total points|Done points", rows(r.byType(), x -> row(x.type(),x.totalTasks(),x.doneTasks(),x.totalPoints(),x.donePoints()))),
            table("by-priority", "By priority", "Priority|Total tasks|Done tasks|Total points|Done points", rows(r.byPriority(), x -> row(x.priority(),x.totalTasks(),x.doneTasks(),x.totalPoints(),x.donePoints()))),
            table("by-assignee", "By assignee", "Assignee|Total tasks|Done tasks|Total points|Done points", rows(r.byAssignee(), x -> row(x.name(),x.totalTasks(),x.doneTasks(),x.totalPoints(),x.donePoints()))),
            table("milestones", "Milestones", "Milestone|Target date|Status|Total tasks|Done tasks|Total points|Done points|Basis|Completion (%)", rows(r.milestones(), x -> row(x.name(),x.targetDate(),x.status(),x.progress().totalTasks(),x.progress().doneTasks(),x.progress().totalPoints(),x.progress().donePoints(),x.progress().basis(),x.progress().percent()))),
            table("risks", "Risks", "Metric|Value", List.of(row("Overdue tasks",risk.overdueTasks()),row("Blocked tasks",risk.blockedTasks()),row("Schedule conflicts",risk.scheduleConflicts()))),
            chart("trend", "Progress trend", "Week start|Week end|Created|Completed", rows(r.trend(),x -> row(x.start(),x.end(),x.created(),x.completed())), Chart.TREND));
    }
    static List<Table> sprint(SprintReportResponse r) {
        var h = r.sprint(); var p = r.completionPercent();
        List<Table> result = new ArrayList<>();
        result.add(table("sprint", "Sprint details", "Metric|Value", List.of(row("Name", h.name()),row("Status",h.status()),row("Start",h.startDate()),row("End",h.endDate()),row("Ended on",h.endedOn()),row("Goal",h.goal()),row("Goal achieved",h.goalAchieved()),row("Goal note",h.goalNote()),row("Cancel reason",h.cancelReason()),row("Live",r.live()),row("Unestimated tasks",r.unestimatedTasks()),row("Completion tasks (%)",p == null ? null : p.tasks()),row("Completion points (%)",p == null ? null : p.points()))));
        result.add(table("summary", "Sprint totals", "Metric|Tasks|Points", List.of(amount("Committed",r.committed()),amount("Added",r.added()),amount("Removed",r.removed()),amount("Completed",r.completed()),amount("Carried over",r.carriedOver()),amount("Not done",r.notDone()))));
        var tasks = r.tasks();
        sprintItems(result,"completed","Completed",tasks.completed());
        sprintItems(result,"carried-over","Carried over",tasks.carriedOver());
        sprintItems(result,"removed","Removed",tasks.removed());
        sprintItems(result,"added-after-start","Added after start",tasks.addedAfterStart());
        sprintItems(result,"not-done","Not done",tasks.notDone());
        return result;
    }
    private static List<Object> amount(String label, SprintReportResponse.Amount amount) {
        return row(label,amount == null ? null : amount.tasks(),amount == null ? null : amount.points());
    }
    private static void sprintItems(List<Table> result, String key, String title, List<SprintReportResponse.Item> items) {
        if (items != null) result.add(detail(key,title,"Task key|Title|Points|Assignee|Deleted",rows(items,x -> row(x.key(),x.title(),x.points(),x.assignees().stream().map(a -> a.name()).collect(java.util.stream.Collectors.joining(", ")),x.deleted()))));
    }
    static List<Table> burndown(BurndownResponse r) {
        var s = r.summary();
        List<List<Object>> values = new ArrayList<>();
        // Every series shares an index; index zero is the Start point (not a daily snapshot).
        for (int i=0; i<r.dates().size(); i++) values.add(row(i == 0 ? "Start" : r.dates().get(i),r.ideal().get(i),r.actual().get(i),r.scopeChanges().get(i)));
        return List.of(table("summary","Burndown summary","Metric|Value",List.of(row("Sprint",r.sprintName()),row("Sprint status",r.sprintStatus()),row("Start",r.startDate()),row("End",r.endDate()),row("Ended on",r.endedOn()),row("Status",r.status()),row("Has daily data",r.hasDailyData()),row("Committed",s.committed()),row("Current scope",s.currentScope()),row("Scope change",s.scopeChange()),row("Done",s.done()),row("Remaining",s.remaining()),row("Days left",s.daysLeft()),row("Unestimated tasks",s.unestimatedTasks()))),
                chart("series","Burndown","Date|Ideal|Actual|Scope change",values,Chart.BURNDOWN));
    }
    static List<Table> velocity(VelocityResponse r) {
        var values = rows(r.sprints(),x -> row(x.name(),x.committedPoints(),x.completedPoints(),x.completedAt()==null?null:LocalDate.ofInstant(x.completedAt(), ZoneOffset.UTC),r.averageVelocity(),r.averageOf()));
        // A single table. Preserve the average metadata even when the report has no sprint bars.
        if (values.isEmpty()) values = List.of(row(null,null,null,null,r.averageVelocity(),r.averageOf()));
        return List.of(chart("velocity","Velocity","Sprint|Committed points|Completed points|Completed on|Average velocity|Average of",values,Chart.VELOCITY));
    }
    static List<Table> time(TimeReportResponse r, String groupBy) {
        var entries = new ArrayList<>(r.entries().content());
        if (groupBy.equals("task")) entries.sort(Comparator.comparing(TimeReportResponse.Entry::taskKey).thenComparing(TimeReportResponse.Entry::workDate,Comparator.reverseOrder()).thenComparing(Comparator.comparingLong(TimeReportResponse.Entry::id).reversed()));
        return List.of(table("summary","Time summary","Entries|Total minutes|Total hours",List.of(row(r.entries().totalElements(),r.totalMinutes(),hours(r.totalMinutes())))),
            table("by-user","By person","Person|Minutes|Hours",rows(r.byUser(),x -> row(name(x.user()),x.totalMinutes(),hours(x.totalMinutes())))),
            table("by-task","By task","Task key|Title|Minutes|Hours",rows(r.byTask(),x -> row(x.taskKey(),x.taskTitle(),x.totalMinutes(),hours(x.totalMinutes())))),
            table("by-day","By day","Date|Minutes|Hours",rows(r.byDay(),x -> row(x.workDate(),x.totalMinutes(),hours(x.totalMinutes())))),
            detail("entries","Time entries","Date|Task key|Title|Person|Minutes|Hours|Note",rows(entries,x -> row(x.workDate(),x.taskKey(),x.taskTitle(),name(x.user()),x.minutes(),hours(x.minutes()),x.note()))));
    }
    static List<Table> workload(WorkloadHistoryResponse r) {
        List<List<Object>> weeks = new ArrayList<>();
        for (var person : r.people()) for (var w : person.weeks()) weeks.add(row(person.userId(),person.name(),w.start(),w.end(),w.thisProject(),w.otherProjects(),w.total(),w.level(),joinDates(w.peakDates())));
        return List.of(table("summary","Workload summary","Scope|Overallocated people",List.of(row(r.scope(),r.overallocatedPeople()))),
            table("people","People","Person|Current member|Overallocated weeks|Average weekly (%)|Highest (%)|Highest week start|Highest week end|Peak dates",rows(r.people(),x -> row(x.name(),x.currentMember(),x.overallocatedWeeks(),x.averageWeekly(),x.highest().total(),x.highest().start(),x.highest().end(),joinDates(x.highest().peakDates())))),
            chart("weeks","Weekly workload","Person ID|Person|Week start|Week end|This project (%)|Other projects (%)|Total (%)|Level|Peak dates",weeks,Chart.WORKLOAD));
    }
    private static String joinDates(List<LocalDate> dates) { return dates.stream().map(LocalDate::toString).collect(java.util.stream.Collectors.joining("; ")); }
}
