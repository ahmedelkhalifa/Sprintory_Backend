package team.sprintory_backend.ai.engine;

import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.project.models.*;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import static team.sprintory_backend.ai.engine.RiskScoring.*;
import static team.sprintory_backend.project.models.ProjectPermission.*;

@Component
public class BottleneckRule implements InsightRule {
    @Override public String version() { return "bottleneck-v1"; }

    @Override public List<Insight> evaluate(InsightContext c) {
        var f = c.risks();
        List<Insight> out = new ArrayList<>();
        var top = f.tasks().stream().filter(RiskFacts.Work::topLevel).toList();
        var byId = top.stream().collect(Collectors.toMap(RiskFacts.Work::id, t -> t));
        var assigned = new TreeMap<Long, List<RiskFacts.Work>>();
        var columns = top.stream().collect(Collectors.groupingBy(RiskFacts.Work::columnId));
        for (var t : top) if (t.category() == BoardColumnCategory.IN_PROGRESS)
            for (long id : t.assignees()) assigned.computeIfAbsent(id, k -> new ArrayList<>()).add(t);

        if (f.workloadVisible()) for (var person : f.people()) {
            int peak = person.peak(c.today(), c.today().plusDays(WORKLOAD_DAYS - 1));
            if (peak <= FULL_WORKLOAD) continue;
            add(out, finding(c, "overloaded", new InsightSubject(SubjectType.PERSON, person.id(), person.name()),
                    "Overloaded team member", "Peak workload (%)", peak, WARNING + peak - FULL_WORKLOAD,
                    List.of(f.paths().aggregate(SourceType.PERSON, person.id(), person.name()),
                            f.paths().aggregate(SourceType.WORKLOAD, c.projectId(), "Workload")),
                    List.of(action("Review allocation", "ADJUST_ALLOCATION", ALLOCATION_MANAGE, "userId", person.id())), true));
        }
        // Public names are independent of workload permissions.
        for (var entry : assigned.entrySet()) {
            var work = entry.getValue();
            if (work.size() <= IN_PROGRESS_LIMIT) continue;
            long id = entry.getKey();
            var sources = new ArrayList<InsightSource>();
            sources.add(f.paths().aggregate(SourceType.PERSON, id,
                    f.personNames().getOrDefault(id, "Member #" + id)));
            work.stream().map(f.paths()::task).forEach(sources::add);
            var actions = work.stream().map(t -> action("Review assignment of " + t.label(),
                    "REVIEW_ASSIGNMENT", EDIT_TASKS, "taskId", t.id())).toList();
            add(out, finding(c, "in-progress", new InsightSubject(SubjectType.PERSON, id,
                            f.personNames().getOrDefault(id, "Member #" + id)),
                    "Too much work in progress", "Tasks in progress", work.size(),
                    WARNING + COUNT_STEP * (work.size() - IN_PROGRESS_LIMIT - 1), sources, actions, ids(work)));
        }
        var residence = ColumnHistory.observed(f);
        var durations = residence.stream().collect(Collectors.groupingBy(ColumnHistory.Residence::columnId));
        Set<Long> inProgress = f.columns().stream().filter(col -> col.category() == BoardColumnCategory.IN_PROGRESS)
                .map(RiskFacts.Column::id).collect(Collectors.toSet());
        double totalDays = residence.stream().filter(r -> inProgress.contains(r.columnId())).mapToDouble(ColumnHistory.Residence::days).sum();
        long totalSamples = residence.stream().filter(r -> inProgress.contains(r.columnId())).count();
        for (var col : f.columns()) {
            var current = columns.getOrDefault(col.id(), List.of());
            var samples = durations.getOrDefault(col.id(), List.of());
            var subject = new InsightSubject(SubjectType.COLUMN, col.id(), col.name());
            var sources = List.of(f.paths().aggregate(SourceType.COLUMN, col.id(), col.name()));
            var actions = current.stream().filter(RiskFacts.Work::open).map(t -> action("Review " + t.label(),
                    "RAISE_TASK_PRIORITY", EDIT_TASKS, "taskId", t.id())).toList();
            if (inProgress.contains(col.id()) && current.size() >= COLUMN_MIN_TASKS && !samples.isEmpty() && totalSamples > samples.size()) {
                double sum = samples.stream().mapToDouble(ColumnHistory.Residence::days).sum();
                double average = sum / samples.size(), other = (totalDays - sum) / (totalSamples - samples.size());
                if (other > 0 && average > COLUMN_RATIO * other) {
                    add(out, finding(c, "stuck-column", subject, "Work is piling up in " + col.name(),
                            "Average residence / other columns (days)", round(average) + " / " + round(other),
                            WARNING + RATIO_STEP * (average / other - COLUMN_RATIO), sources, actions,
                            ids(current)));
                }
            }
            if (c.template() == ProjectTemplate.KANBAN && col.limit() != null && current.size() > col.limit()) {
                long continuous = samples.stream().filter(ColumnHistory.Residence::current)
                        .filter(r -> Duration.between(r.start(), f.now()).compareTo(Duration.ofDays(WIP_DAYS)) > 0).count();
                if (continuous > col.limit()) add(out, finding(c, "wip", subject, "WIP limit exceeded for over two days",
                        "Continuously present tasks / limit", continuous + " / " + col.limit(),
                        WARNING + COUNT_STEP * (continuous - col.limit() - 1), sources, actions, List.of(col.limit(), ids(current))));
            }
        }
        var hubs = new TreeMap<Long, List<RiskFacts.Work>>();
        f.blockers().forEach((blocked, blockers) -> {
            var dependent = byId.get(blocked);
            if (dependent != null && dependent.open()) for (long blocker : blockers)
                hubs.computeIfAbsent(blocker, k -> new ArrayList<>()).add(dependent);
        });
        hubs.forEach((id, work) -> {
            var hub = byId.get(id);
            if (hub == null || !hub.open() || work.size() < HUB_LIMIT) return;
            var sources = new ArrayList<InsightSource>();
            sources.add(f.paths().task(hub));
            work.stream().sorted(Comparator.comparingLong(RiskFacts.Work::id)).map(f.paths()::task).forEach(sources::add);
            add(out, finding(c, "hub", subject(hub), "Task blocks multiple open tasks", "Open tasks blocked", work.size(),
                    WARNING + COUNT_STEP * (work.size() - HUB_LIMIT), sources,
                    List.of(action("Work on blocker first", "RAISE_TASK_PRIORITY", EDIT_TASKS, "taskId", id)), ids(work)));
        });
        var sprint = f.sprint();
        if (c.template() == ProjectTemplate.SCRUM && sprint != null
                && ChronoUnit.DAYS.between(c.today(), sprint.endDate()) < UNASSIGNED_SPRINT_DAYS) {
            var work = top.stream().filter(t -> t.open() && Objects.equals(t.sprintId(), sprint.sprintId()) && t.assignees().isEmpty()).toList();
            if (!work.isEmpty()) {
                var sources = new ArrayList<InsightSource>();
                sources.add(f.paths().sprint(sprint));
                work.stream().map(f.paths()::task).forEach(sources::add);
                add(out, finding(c, "unassigned-sprint", new InsightSubject(SubjectType.SPRINT, sprint.sprintId(), sprint.sprintName()),
                        "Sprint has unassigned work", "Unassigned open tasks", work.size(), WARNING + COUNT_STEP * (work.size() - 1),
                        sources, work.stream().map(t -> action("Assign " + t.label(), "REVIEW_ASSIGNMENT",
                                EDIT_TASKS, "taskId", t.id())).toList(), ids(work)));
            }
        }
        return List.copyOf(out);
    }

    private Insight finding(InsightContext c, String kind, InsightSubject subject, String title, String label,
                            Object value, double score, List<InsightSource> sources, List<SuggestedAction> actions, Object facts) {
        return insight(c, InsightType.BOTTLENECK, version(), kind, subject, title,
                List.of(factor(label, value, 1, clamp(score))), sources, actions, facts);
    }
    private static List<Long> ids(List<RiskFacts.Work> work) { return work.stream().map(RiskFacts.Work::id).sorted().toList(); }
    private static double round(double n) { return Math.round(n * 100) / 100.0; }
    private static void add(List<Insight> list, Insight i) { if (i != null) list.add(i); }
}
