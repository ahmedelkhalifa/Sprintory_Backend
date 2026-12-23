package team.sprintory_backend.ai.engine;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.engine.TaskFacts.MilestoneFacts;
import team.sprintory_backend.ai.engine.TaskFacts.TaskRef;
import team.sprintory_backend.ai.models.Insight;
import team.sprintory_backend.ai.models.InsightExplanation;
import team.sprintory_backend.ai.models.InsightFactor;
import team.sprintory_backend.ai.models.InsightSeverity;
import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.ai.models.InsightSubject;
import team.sprintory_backend.ai.models.InsightType;
import team.sprintory_backend.ai.models.SubjectType;
import team.sprintory_backend.ai.models.SuggestedAction;
import team.sprintory_backend.milestone.models.MilestoneStatus;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.sprint.dto.ActiveSprintStatus;
import team.sprintory_backend.sprint.models.BurndownStatus;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * PMP-197: scores the open tasks and suggests raising a priority (docs/ai-docs.md §12). Pure: every
 * fact and "today" come in through the context. Changing a weight, points or a band changes every
 * score, so raise {@link #VERSION} with it.
 */
@Component
@RequiredArgsConstructor
public class PriorityRule implements InsightRule {

    static final String VERSION = "priority-v2";

    private static final double DUE_DATE_WEIGHT = 0.25;
    private static final double BLOCKING_WEIGHT = 0.20;
    private static final double MILESTONE_WEIGHT = 0.15;
    private static final double PRIORITY_WEIGHT = 0.15;
    private static final double SPRINT_WEIGHT = 0.10;
    private static final double TYPE_WEIGHT = 0.10;
    private static final double WAITING_WEIGHT = 0.05;

    /** The lowest score of each band; below the last one is LOWEST. */
    private static final int HIGHEST_FROM = 60;
    private static final int HIGH_FROM = 45;
    private static final int MEDIUM_FROM = 30;
    private static final int LOW_FROM = 15;

    private static final int FULL_WAIT_DAYS = 30;

    /** Linked blockers and linked blocked tasks, each; the factor still shows the full number. */
    private static final int MAX_LINKED = 10;

    private static final String INHERITED = "Urgency of a task it blocks";

    private final AiSources sources;

    /**
     * @param suggested never lower than the task's own priority
     * @param hint      what to finish first; null when the task is not blocked
     * @param insight   null when the suggestion equals the current priority
     */
    public record ScoredTask(TaskFacts task, int score, TaskPriority suggested, String hint,
                             InsightExplanation explanation, Insight insight) { }

    @Override
    public String version() {
        return VERSION;
    }

    @Override
    public List<Insight> evaluate(InsightContext context) {
        return score(context).stream().map(ScoredTask::insight).filter(Objects::nonNull).toList();
    }

    /**
     * Every open task in the suggested order. A blocker takes over the urgency of the most urgent open task
     * it blocks (§12.4), so it never ranks below it; on equal scores, fewer open blockers come first, which
     * puts a blocker before every task waiting for it.
     */
    public List<ScoredTask> score(InsightContext context) {
        Long firstInBacklog = context.openTasks().stream().filter(task -> task.sprintId() == null)
                .min(Comparator.comparingLong(TaskFacts::backlogRank).thenComparing(TaskFacts::id))
                .map(TaskFacts::id).orElse(null);
        Map<Long, List<InsightFactor>> factors = new HashMap<>();
        Map<Long, Integer> own = new HashMap<>();
        Map<Long, Integer> openBlockers = new HashMap<>();
        for (TaskFacts task : context.openTasks()) {
            List<InsightFactor> list = factors(context, task);
            factors.put(task.id(), list);
            own.put(task.id(), total(list));
            task.blocks().forEach(blocked -> openBlockers.merge(blocked.id(), 1, Integer::sum));
        }
        return context.openTasks().stream()
                .map(task -> score(context, task, withInherited(task, factors.get(task.id()), own), firstInBacklog))
                .sorted(Comparator.comparingInt(ScoredTask::score).reversed()
                        .thenComparing(scored -> openBlockers.getOrDefault(scored.task().id(), 0))
                        .thenComparing(scored -> scored.task().dueDate(), Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(scored -> scored.task().backlogRank())
                        .thenComparing(scored -> scored.task().id()))
                .toList();
    }

    /** The seven factors of §12.2 from the task's own facts. */
    private static List<InsightFactor> factors(InsightContext context, TaskFacts task) {
        LocalDate today = context.today();
        MilestoneFacts milestone = task.milestone();
        ActiveSprintStatus sprint = context.activeSprint();
        boolean inActiveSprint = sprint != null && Objects.equals(task.sprintId(), sprint.id());
        boolean behind = inActiveSprint && sprint.burndownStatus() == BurndownStatus.BEHIND;
        long waitingDays = ChronoUnit.DAYS.between(task.createdOn(), today);
        return List.of(
                factor("Due date", task.dueDate() == null ? "None" : task.dueDate().toString(),
                        DUE_DATE_WEIGHT, duePoints(today, task.dueDate())),
                factor("Open tasks it blocks", task.blocks().size(), BLOCKING_WEIGHT, blockingPoints(task.blocks().size())),
                factor("Milestone", milestone == null ? "None" : milestone.name() + " (" + milestone.targetDate() + ")",
                        MILESTONE_WEIGHT, milestonePoints(today, milestone)),
                factor("Current priority", task.priority().name(), PRIORITY_WEIGHT, priorityPoints(task.priority())),
                factor("Sprint", !inActiveSprint ? "Not in the active sprint" : sprint.name() + (behind ? " (Behind)" : ""),
                        SPRINT_WEIGHT, !inActiveSprint ? 0 : behind ? 100 : 50),
                factor("Type", task.type().name(), TYPE_WEIGHT, typePoints(task.type())),
                factor("Days since created", waitingDays, WAITING_WEIGHT,
                        100.0 * Math.min(waitingDays, FULL_WAIT_DAYS) / FULL_WAIT_DAYS));
    }

    /**
     * Adds the eighth factor: the points that lift the task to the own score of the most urgent open task it
     * blocks, nearest first on a tie; 0 when none scores higher. Tasks left in an ended sprint have no score.
     */
    private static List<InsightFactor> withInherited(TaskFacts task, List<InsightFactor> factors,
                                                     Map<Long, Integer> own) {
        int score = own.get(task.id());
        TaskRef urgent = task.blocks().stream().filter(blocked -> own.containsKey(blocked.id()))
                .max(Comparator.comparingInt(blocked -> own.get(blocked.id()))).orElse(null);
        int lift = urgent == null ? 0 : Math.max(0, own.get(urgent.id()) - score);
        List<InsightFactor> result = new ArrayList<>(factors);
        result.add(new InsightFactor(INHERITED, lift == 0 ? "None" : urgent.key() + " (" + (score + lift) + ")",
                1, lift));
        return result;
    }

    private static int total(List<InsightFactor> factors) {
        return (int) Math.round(round(factors.stream().mapToDouble(InsightFactor::contribution).sum()));
    }

    private ScoredTask score(InsightContext context, TaskFacts task, List<InsightFactor> factors, Long firstInBacklog) {
        LocalDate today = context.today();
        MilestoneFacts milestone = task.milestone();
        ActiveSprintStatus sprint = context.activeSprint();
        boolean inActiveSprint = sprint != null && Objects.equals(task.sprintId(), sprint.id());
        boolean behind = inActiveSprint && sprint.burndownStatus() == BurndownStatus.BEHIND;
        int duePoints = duePoints(today, task.dueDate());
        int milestonePoints = milestonePoints(today, milestone);
        int score = total(factors);

        // Only raise: a low score often just means nobody entered a date or a link (§12.3).
        TaskPriority band = band(score);
        TaskPriority suggested = band.compareTo(task.priority()) < 0 ? band : task.priority();
        String hint = hint(task.blockers());
        var explanation = new InsightExplanation(factors,
                sources(context, task, inActiveSprint ? sprint : null), VERSION);
        if (suggested == task.priority()) return new ScoredTask(task, score, suggested, hint, explanation, null);

        // The facts that bring a dismissed suggestion back (§12.8). The waiting days are left out:
        // they grow daily, so every dismissal would end the next day.
        String facts = String.join("|", task.priority().name(), suggested.name(), task.type().name(),
                task.dueDate() + ":" + duePoints, sortedIds(task.blockers()), sortedIds(task.blocks()),
                milestone == null ? "-" : milestone.id() + ":" + milestone.targetDate() + ":" + milestonePoints,
                inActiveSprint ? sprint.id() + ":" + behind : "-");
        var subject = new InsightSubject(SubjectType.TASK, task.id(), task.key() + " " + task.title());
        int levels = task.priority().ordinal() - suggested.ordinal();
        Insight insight = new Insight(
                InsightKeys.create(InsightType.PRIORITY, subject, context.projectId(), VERSION, facts),
                InsightType.PRIORITY, levels >= 2 ? InsightSeverity.WARNING : InsightSeverity.INFO, score,
                "Raise " + task.key() + " to " + label(suggested) + (hint == null ? "" : ". " + hint),
                subject, explanation, actions(context, task, suggested, firstInBacklog));
        return new ScoredTask(task, score, suggested, hint, explanation, insight);
    }

    private static int duePoints(LocalDate today, LocalDate dueDate) {
        if (dueDate == null) return 0;
        long days = ChronoUnit.DAYS.between(today, dueDate);
        return days < 0 ? 100 : days <= 3 ? 80 : days <= 7 ? 50 : days <= 14 ? 25 : 0;
    }

    private static int blockingPoints(int tasks) {
        return tasks == 0 ? 0 : tasks == 1 ? 40 : tasks <= 3 ? 70 : 100;
    }

    private static int milestonePoints(LocalDate today, MilestoneFacts milestone) {
        if (milestone == null) return 0;
        if (milestone.status() == MilestoneStatus.OVERDUE) return 100;
        long days = ChronoUnit.DAYS.between(today, milestone.targetDate());
        return days <= 7 ? 70 : days <= 14 ? 40 : 0;
    }

    private static int priorityPoints(TaskPriority priority) {
        return switch (priority) {
            case HIGHEST -> 100;
            case HIGH -> 75;
            case MEDIUM -> 50;
            case LOW -> 25;
            case LOWEST -> 0;
        };
    }

    private static int typePoints(TaskType type) {
        return switch (type) {
            case BUG -> 100;
            case STORY -> 50;
            case TASK -> 30;
        };
    }

    private static TaskPriority band(int score) {
        return score >= HIGHEST_FROM ? TaskPriority.HIGHEST
                : score >= HIGH_FROM ? TaskPriority.HIGH
                : score >= MEDIUM_FROM ? TaskPriority.MEDIUM
                : score >= LOW_FROM ? TaskPriority.LOW : TaskPriority.LOWEST;
    }

    private static InsightFactor factor(String label, Object value, double weight, double points) {
        return new InsightFactor(label, value, weight, round(weight * points));
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private static String hint(List<TaskRef> blockers) {
        if (blockers.isEmpty()) return null;
        String first = "Finish " + blockers.get(0).key();
        return blockers.size() == 1 ? first + " first." : first + " and " + (blockers.size() - 1) + " more first.";
    }

    private List<InsightSource> sources(InsightContext context, TaskFacts task, ActiveSprintStatus sprint) {
        List<InsightSource> result = new ArrayList<>();
        result.add(sources.task(context, task.id(), task.key() + " " + task.title()));
        task.blockers().stream().limit(MAX_LINKED)
                .forEach(t -> result.add(sources.task(context, t.id(), t.key() + " " + t.title())));
        task.blocks().stream().limit(MAX_LINKED)
                .forEach(t -> result.add(sources.task(context, t.id(), t.key() + " " + t.title())));
        if (task.milestone() != null) {
            result.add(sources.milestone(context, task.milestone().id(), task.milestone().name()));
        }
        if (sprint != null) result.add(sources.sprint(context, sprint.id(), sprint.name() + " burndown"));
        return result;
    }

    private static List<SuggestedAction> actions(InsightContext context, TaskFacts task, TaskPriority suggested,
                                                 Long firstInBacklog) {
        List<SuggestedAction> actions = new ArrayList<>();
        actions.add(new SuggestedAction("Set priority to " + label(suggested), "SET_PRIORITY",
                Map.of("taskId", task.id(), "priority", suggested.name()), ProjectPermission.EDIT_TASKS));
        if (context.template() == ProjectTemplate.SCRUM && task.sprintId() == null && firstInBacklog != task.id()) {
            actions.add(new SuggestedAction("Move to top of backlog", "REPRIORITIZE_TASK",
                    Map.of("taskId", task.id(), "position", "TOP"), ProjectPermission.MANAGE_BACKLOG));
        }
        return actions;
    }

    private static String sortedIds(List<TaskRef> tasks) {
        return tasks.stream().map(TaskRef::id).sorted().toList().toString();
    }

    private static String label(TaskPriority priority) {
        return priority.name().charAt(0) + priority.name().substring(1).toLowerCase(Locale.ROOT);
    }
}
