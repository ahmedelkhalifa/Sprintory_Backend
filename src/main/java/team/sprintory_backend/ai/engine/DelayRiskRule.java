package team.sprintory_backend.ai.engine;

import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.milestone.dto.MilestoneProgress;
import team.sprintory_backend.milestone.models.MilestoneStatus;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.sprint.models.BurndownStatus;
import team.sprintory_backend.sprint.services.SprintCapacityCalculator;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import static team.sprintory_backend.ai.engine.RiskScoring.*;
import static team.sprintory_backend.project.models.ProjectPermission.*;

@Component
public class DelayRiskRule implements InsightRule {
    @Override public String version() { return "delay-risk-v1"; }

    @Override public List<Insight> evaluate(InsightContext context) {
        List<Insight> result = new ArrayList<>(taskRisks(context));
        var facts = context.risks();
        var sprint = facts.sprint();
        if (context.template() == ProjectTemplate.SCRUM && sprint != null && sprint.status() == BurndownStatus.BEHIND) {
            var s = sprint.summary();
            LocalDate through = sprint.today().isAfter(sprint.endDate()) ? sprint.endDate() : sprint.today();
            boolean calendar = SprintCapacityCalculator.workingDays(sprint.startDate(), sprint.endDate()) == 0;
            int elapsed = Math.max(1, calendar ? (int) ChronoUnit.DAYS.between(sprint.startDate(), through) + 1
                    : SprintCapacityCalculator.workingDays(sprint.startDate(), through));
            double rate = (double) s.done() / elapsed;
            double missed = Math.max(0, s.remaining() - rate * s.daysLeft());
            double risk = 40 + 60 * missed / Math.max(1, s.remaining());
            add(result, insight(context, InsightType.DELAY_RISK, version(), "sprint",
                    new InsightSubject(SubjectType.SPRINT, sprint.sprintId(), sprint.sprintName()),
                    "Sprint is behind: " + Math.round(missed) + " points likely to be missed",
                    List.of(factor("Projected points missed", Math.round(missed), 1, risk),
                            factor("Average daily done points", Math.round(rate * 100) / 100.0, 0, 0),
                            factor("Working days left", s.daysLeft(), 0, 0)),
                    List.of(facts.paths().sprint(sprint)), List.of(action("Review sprint scope",
                            "REVIEW_SPRINT_SCOPE", MANAGE_SPRINTS, "sprintId", sprint.sprintId())),
                    List.of(sprint.startDate(), sprint.endDate(), s.committed(), s.currentScope(),
                            s.scopeChange(), s.done(), s.remaining(), s.unestimatedTasks())));
        }
        Set<Long> high = result.stream().filter(i -> i.subject().type() == SubjectType.TASK && i.score() >= CRITICAL)
                .map(i -> i.subject().id()).collect(Collectors.toSet());
        var linked = facts.tasks().stream().filter(t -> t.topLevel() && t.milestoneId() != null)
                .collect(Collectors.groupingBy(RiskFacts.Work::milestoneId));
        for (var milestone : facts.milestones()) {
            var work = linked.getOrDefault(milestone.id(), List.of());
            long done = work.stream().filter(t -> !t.open()).count();
            long totalPoints = work.stream().mapToLong(RiskFacts.Work::points).sum();
            long donePoints = work.stream().filter(t -> !t.open()).mapToLong(RiskFacts.Work::points).sum();
            var status = MilestoneStatus.of(context.today(), milestone.target(), done, work.size());
            if (status == MilestoneStatus.EMPTY || status == MilestoneStatus.REACHED
                    || milestone.target().isAfter(context.today().plusDays(MILESTONE_DAYS))) continue;
            int progress = MilestoneProgress.of(work.size(), done, totalPoints, donePoints).percent();
            var start = work.stream().map(RiskFacts.Work::start).filter(Objects::nonNull).min(LocalDate::compareTo);
            double expected = start.map(d -> context.today().isBefore(d) ? 0.0 :
                    100.0 * Math.min(1, (double) ChronoUnit.DAYS.between(d, context.today())
                            / Math.max(1, ChronoUnit.DAYS.between(d, milestone.target())))).orElse(0.0);
            var risky = work.stream().filter(t -> high.contains(t.id())).toList();
            double gap = expected - progress;
            if (gap <= 0 && risky.isEmpty()) continue;
            // Keep the existing max-score formula, but explain the two triggers separately.
            double gapPoints = gap > 0 ? Math.max(WARNING, gap) : 0;
            double highRiskPoints = risky.isEmpty() ? 0 : Math.max(0, CRITICAL - gapPoints);
            var sources = new ArrayList<InsightSource>();
            sources.add(facts.paths().milestone(milestone));
            risky.forEach(t -> sources.add(facts.paths().task(t)));
            add(result, insight(context, InsightType.DELAY_RISK, version(), "milestone",
                    new InsightSubject(SubjectType.MILESTONE, milestone.id(), milestone.name()), "Milestone at risk",
                    List.of(factor("Actual progress (%)", progress, 0, 0),
                            factor("Expected progress (%)", Math.round(expected), 0, 0),
                            factor("Progress gap (percentage points)", Math.round(gap * 100) / 100.0, 1, gapPoints),
                            factor("High-risk linked tasks", risky.size(), 1, highRiskPoints)),
                    sources, List.of(action("Review milestone target date", "RESCHEDULE_MILESTONE", MILESTONE_MANAGE,
                            "milestoneId", milestone.id())), List.of(milestone.target(), start.toString(), progress,
                            work.stream().map(RiskFacts.Work::id).sorted().toList(),
                            risky.stream().map(RiskFacts.Work::id).sorted().toList())));
        }
        return List.copyOf(result);
    }

    public List<Insight> taskRisks(InsightContext c) {
        var f = c.risks();
        var byId = f.tasks().stream().collect(Collectors.toMap(RiskFacts.Work::id, t -> t));
        var children = f.tasks().stream().filter(t -> t.parentId() != null)
                .collect(Collectors.groupingBy(RiskFacts.Work::parentId));
        // Peak for a person and deadline is memoized within this evaluation only.
        Map<LocalDate, Map<Long, Integer>> peaks = new HashMap<>();
        List<Insight> out = new ArrayList<>();
        for (var task : f.tasks()) {
            if (!task.open() || !task.topLevel() || task.due() == null) continue;
            long days = ChronoUnit.DAYS.between(c.today(), task.due());
            var blockers = f.blockers().getOrDefault(task.id(), List.of()).stream().map(byId::get)
                    .filter(Objects::nonNull).filter(RiskFacts.Work::open).sorted(Comparator.comparingLong(RiskFacts.Work::id)).toList();
            boolean later = blockers.stream().anyMatch(t -> t.due() != null && t.due().isAfter(task.due()));
            var subtasks = children.getOrDefault(task.id(), List.of());
            long undone = subtasks.stream().filter(RiskFacts.Work::open).count();
            var factors = new ArrayList<InsightFactor>();
            var sources = new ArrayList<InsightSource>();
            sources.add(f.paths().task(task));
            blockers.forEach(b -> sources.add(f.paths().task(b)));
            factors.add(factor("Days until due", days, TIME, time(days, task.category())));
            factors.add(factor(later ? "Open blocker due after task" : "Open blockers", blockers.size(), BLOCKED,
                    blockers.isEmpty() ? 0 : later ? LATER_BLOCKER_SCORE : OPEN_BLOCKER_SCORE));
            factors.add(factor("Unfinished subtasks (%)", subtasks.isEmpty() ? 0 : Math.round(100.0 * undone / subtasks.size()),
                    SUBTASKS, subtasks.isEmpty() ? 0 : 100.0 * undone / subtasks.size()));
            var actions = new ArrayList<SuggestedAction>();
            boolean overloaded = false;
            if (f.workloadVisible()) {
                var loads = peaks.computeIfAbsent(task.due(), d -> f.people().stream().collect(Collectors.toMap(
                        RiskFacts.Person::id, p -> p.peak(c.today(), d.isBefore(c.today()) ? c.today() : d))));
                int peak = task.assignees().stream().mapToInt(id -> loads.getOrDefault(id, 0)).max().orElse(0);
                overloaded = peak > FULL_WORKLOAD;
                factors.add(factor("Highest assignee workload (%)", peak, OVERLOAD, overloaded ? 100 : 0));
                if (!task.assignees().isEmpty()) sources.add(f.paths().aggregate(SourceType.WORKLOAD, c.projectId(), "Workload"));
                if (peak > FULL_WORKLOAD || task.assignees().isEmpty()) {
                    f.people().stream().filter(p -> !task.assignees().contains(p.id()))
                            .min(Comparator.comparingInt((RiskFacts.Person p) -> loads.get(p.id())).thenComparingLong(RiskFacts.Person::id))
                            .filter(p -> task.assignees().isEmpty() || loads.get(p.id()) < peak)
                            .ifPresent(p -> actions.add(new SuggestedAction("Reassign to " + p.name() + " (" + loads.get(p.id()) + "%)",
                                    "REASSIGN_TASK", Map.of("taskId", task.id(), "assigneeId", p.id()), EDIT_TASKS)));
                }
            }
            factors.add(factor("Unassigned", task.assignees().isEmpty(), UNASSIGNED,
                    days <= UNASSIGNED_DAYS && task.assignees().isEmpty() ? 100 : 0));
            factors.add(factor("Earlier sprint carry-overs", task.carried(), CARRY, Math.min(100, ((double) CARRY_PER_SPRINT) * task.carried())));
            actions.add(action("Review due date", "RESCHEDULE_TASK", EDIT_TASKS, "taskId", task.id()));
            actions.add(action("Raise priority", "RAISE_TASK_PRIORITY", EDIT_TASKS, "taskId", task.id()));
            blockers.forEach(b -> actions.add(action("Work on blocker " + b.label() + " first", "RAISE_TASK_PRIORITY", EDIT_TASKS, "taskId", b.id())));
            actions.add(action("Split into subtasks", "SPLIT_TASK", EDIT_TASKS, "taskId", task.id()));
            if (f.sprint() != null && Objects.equals(task.sprintId(), f.sprint().sprintId()))
                actions.add(action("Move out of the sprint", "MOVE_OUT_OF_SPRINT", MANAGE_SPRINTS, "taskId", task.id()));
            // Preserve all six weights. An overdue open task is never silently below WARNING.
            double weighted = factors.stream().mapToDouble(InsightFactor::contribution).sum();
            if (days < 0 && weighted < WARNING) {
                factors.add(new InsightFactor("Overdue minimum warning adjustment", true, 0, WARNING - weighted));
            }
            add(out, insight(c, InsightType.DELAY_RISK, version(), "task", subject(task), "Task at risk of delay",
                    factors, sources, actions, List.of(task.due(), task.category(), task.assignees(),
                            Objects.toString(task.sprintId(), ""), task.carried(), overloaded,
                            blockers.stream().map(b -> b.id() + ":" + b.due()).toList(), subtasks.stream().map(t -> t.id() + ":" + t.open()).sorted().toList())));
        }
        return out;
    }

    static double time(long days, BoardColumnCategory category) {
        if (days < 0) return MAX_SCORE;
        if (category == BoardColumnCategory.TODO) {
            if (days <= IMMINENT_DAYS) return IMMINENT_TODO_SCORE;
            if (days <= NEAR_DAYS) return NEAR_TASK_SCORE;
            return Math.max(0, NEAR_TASK_SCORE - TIME_DECAY * (days - NEAR_DAYS));
        }
        return Math.max(0, NEAR_TASK_SCORE - TIME_DECAY * days);
    }

    private static void add(List<Insight> list, Insight i) { if (i != null) list.add(i); }
}
