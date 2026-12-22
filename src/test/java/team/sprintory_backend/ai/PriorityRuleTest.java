package team.sprintory_backend.ai;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.engine.InsightContext;
import team.sprintory_backend.ai.engine.PriorityRule;
import team.sprintory_backend.ai.engine.PriorityRule.ScoredTask;
import team.sprintory_backend.ai.engine.TaskFacts;
import team.sprintory_backend.ai.engine.TaskFacts.MilestoneFacts;
import team.sprintory_backend.ai.engine.TaskFacts.TaskRef;
import team.sprintory_backend.ai.models.InsightFactor;
import team.sprintory_backend.ai.models.InsightSeverity;
import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.ai.models.SuggestedAction;
import team.sprintory_backend.milestone.models.MilestoneStatus;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.sprint.dto.ActiveSprintStatus;
import team.sprintory_backend.sprint.models.BurndownStatus;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;

/** The rules of docs/ai-docs.md §12. */
class PriorityRuleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 19);
    private static final ActiveSprintStatus BEHIND = new ActiveSprintStatus(4L, "Sprint 4", BurndownStatus.BEHIND);
    private static final ActiveSprintStatus ON_TRACK = new ActiveSprintStatus(4L, "Sprint 4", BurndownStatus.ON_TRACK);

    private final PriorityRule rule = new PriorityRule(new AiSources(
            "/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}",
            "/workspaces/{workspaceId}/projects/{projectId}",
            "/workspaces/{workspaceId}/projects/{projectId}/sprints/{sprintId}",
            "/workspaces/{workspaceId}/projects/{projectId}/milestones/{milestoneId}"));

    @Test
    void theStorysExampleIsSuggestedAsHighest() {
        TaskFacts bug = task(42, TaskType.BUG, TaskPriority.MEDIUM, 1, 12, 4L, null, refs(29), refs(51, 53));

        ScoredTask scored = rule.score(context(ProjectTemplate.SCRUM, BEHIND, bug)).get(0);

        assertEquals(List.of(20.0, 14.0, 0.0, 7.5, 10.0, 10.0, 2.0, 0.0),
                scored.explanation().factors().stream().map(InsightFactor::contribution).toList());
        assertEquals(64, scored.score());
        assertEquals(TaskPriority.HIGHEST, scored.suggested());
        assertEquals(InsightSeverity.WARNING, scored.insight().severity());
        assertEquals("Raise MOB-42 to Highest. Finish MOB-29 first.", scored.insight().title());
        assertEquals(List.of("/workspaces/7/projects/12/tasks/42", "/workspaces/7/projects/12/tasks/29",
                        "/workspaces/7/projects/12/tasks/51", "/workspaces/7/projects/12/tasks/53",
                        "/workspaces/7/projects/12/sprints/4"),
                scored.explanation().sources().stream().map(InsightSource::link).toList());
    }

    @Test
    void eachFactorChangesAtItsDocumentedLimits() {
        int[] dueIn = {-1, 0, 3, 4, 7, 8, 14, 15};
        double[] duePoints = {25, 20, 20, 12.5, 12.5, 6.25, 6.25, 0};
        for (int i = 0; i < dueIn.length; i++) {
            assertEquals(duePoints[i], contribution("Due date", null, plain(dueIn[i], null)), "due in " + dueIn[i]);
        }
        assertEquals(0, contribution("Due date", null, plain(null, null)));

        double[] blockingPoints = {0, 8, 14, 14, 20};
        for (int count = 0; count < blockingPoints.length; count++) {
            TaskRef[] blocked = LongStream.rangeClosed(1, count).mapToObj(PriorityRuleTest::ref).toArray(TaskRef[]::new);
            assertEquals(blockingPoints[count], contribution("Open tasks it blocks", null,
                    task(42, TaskType.TASK, TaskPriority.LOW, null, 0, null, null, List.of(), List.of(blocked))));
        }

        int[] targetIn = {0, 7, 8, 14, 15};
        double[] milestonePoints = {10.5, 10.5, 6, 6, 0};
        for (int i = 0; i < targetIn.length; i++) {
            assertEquals(milestonePoints[i], contribution("Milestone", null,
                    plain(null, milestone(targetIn[i], MilestoneStatus.UPCOMING))), "target in " + targetIn[i]);
        }
        assertEquals(15, contribution("Milestone", null, plain(null, milestone(-1, MilestoneStatus.OVERDUE))));

        TaskFacts inSprint = task(42, TaskType.TASK, TaskPriority.LOW, null, 0, 4L, null, List.of(), List.of());
        assertEquals(5, contribution("Sprint", ON_TRACK, inSprint));
        assertEquals(0, contribution("Sprint", new ActiveSprintStatus(3L, "Sprint 3", BurndownStatus.BEHIND), inSprint),
                "another sprint is active");

        assertEquals(2.5, contribution("Days since created", null, waiting(15)));
        assertEquals(5, contribution("Days since created", null, waiting(45)));
    }

    @Test
    void bandsStartAtTheirDocumentedScores() {
        MilestoneFacts overdue = milestone(-1, MilestoneStatus.OVERDUE);
        // A Lowest bug: 10 for its type, then 5 after 30 days and 4.33 after 26.
        for (int days : new int[]{30, 26}) {
            boolean reached = days == 30;
            assertBand(reached ? 15 : 14, reached ? TaskPriority.LOW : TaskPriority.LOWEST,
                    lowestBug(days, null, null, null, 0));
            assertBand(reached ? 30 : 29, reached ? TaskPriority.MEDIUM : TaskPriority.LOW,
                    lowestBug(days, null, null, overdue, 0));
            assertBand(reached ? 45 : 44, reached ? TaskPriority.HIGH : TaskPriority.MEDIUM,
                    lowestBug(days, -1, 4L, null, 0));
            assertBand(reached ? 60 : 59, reached ? TaskPriority.HIGHEST : TaskPriority.HIGH,
                    lowestBug(days, -1, null, null, 4));
        }
        assertEquals(InsightSeverity.INFO, only(null, lowestBug(30, null, null, null, 0)).insight().severity(),
                "one level higher");
    }

    @Test
    void neverSuggestsALowerPriority() {
        ScoredTask scored = only(null, task(42, TaskType.STORY, TaskPriority.HIGHEST, null, 0, null, null,
                refs(29, 30, 31), List.of()));

        assertEquals(20, scored.score());
        assertEquals(TaskPriority.HIGHEST, scored.suggested());
        assertNull(scored.insight());
        assertEquals("Finish MOB-29 and 2 more first.", scored.hint(), "blocked is shown without a mismatch too");
    }

    @Test
    void equalScoresAreOrderedByDueDateThenBacklogRank() {
        // Due in 20, 30 or never all give 0 points; the backlog rank is the id.
        var scored = rule.score(context(ProjectTemplate.SCRUM, null, plain(3, null, null), plain(2, null, null),
                plain(4, 30, null), plain(5, 20, null), plain(6, 1, null)));

        assertEquals(List.of(6L, 5L, 4L, 2L, 3L), scored.stream().map(s -> s.task().id()).toList());
    }

    @Test
    void aBlockerTakesOverTheUrgencyOfWhatItBlocksAndComesFirst() {
        // 1 blocks 2 blocks 3 (blocks are transitive). 3 is an overdue Highest bug; 1 and 2 are plain.
        TaskFacts first = task(1, TaskType.TASK, TaskPriority.LOW, null, 0, null, null, List.of(), refs(2, 3));
        TaskFacts second = task(2, TaskType.TASK, TaskPriority.LOW, null, 0, null, null, refs(1), refs(3));
        TaskFacts urgent = task(3, TaskType.BUG, TaskPriority.HIGHEST, -1, 0, null, null, refs(2), List.of());

        var scored = rule.score(context(ProjectTemplate.SCRUM, null, urgent, second, first));

        assertEquals(List.of(1L, 2L, 3L), scored.stream().map(s -> s.task().id()).toList());
        assertEquals(List.of(50, 50, 50), scored.stream().map(ScoredTask::score).toList());
        assertEquals("MOB-3 (50)", scored.get(0).explanation().factors().get(7).value());
        assertEquals(TaskPriority.HIGH, scored.get(0).suggested());
    }

    @Test
    void onlyTheDocumentedFactsChangeTheKey() {
        String key = key(TaskType.BUG, 1, 12, refs(29));

        assertEquals(key, key(TaskType.BUG, 1, 13, refs(29)), "waiting one more day");
        assertNotEquals(key, key(TaskType.BUG, 2, 12, refs(29)), "another due date with the same points");
        assertNotEquals(key, key(TaskType.BUG, 1, 12, refs(30)), "another blocker");
        assertNotEquals(key, key(TaskType.STORY, 1, 12, refs(29)), "another type");
    }

    @Test
    void moveToTopIsOfferedOnlyInAScrumBacklogBelowTheFirstTask() {
        TaskFacts first = plain(1, -1, null), second = plain(2, -1, null);
        assertEquals(List.of(List.of("SET_PRIORITY"), List.of("SET_PRIORITY", "REPRIORITIZE_TASK")),
                actions(ProjectTemplate.SCRUM, first, second));
        assertEquals(List.of(List.of("SET_PRIORITY"), List.of("SET_PRIORITY")),
                actions(ProjectTemplate.KANBAN, first, second));
        TaskFacts inSprint = task(3, TaskType.TASK, TaskPriority.LOW, -1, 0, 4L, null, List.of(), List.of());
        assertEquals(List.of(List.of("SET_PRIORITY")), actions(ProjectTemplate.SCRUM, inSprint));
    }

    private List<List<String>> actions(ProjectTemplate template, TaskFacts... tasks) {
        return rule.evaluate(context(template, null, tasks)).stream()
                .map(i -> i.suggestedActions().stream().map(SuggestedAction::type).toList()).toList();
    }

    private String key(TaskType type, Integer dueIn, int waitingDays, List<TaskRef> blockers) {
        return only(BEHIND, task(42, type, TaskPriority.LOW, dueIn, waitingDays, 4L, null, blockers, List.of()))
                .insight().key();
    }

    private void assertBand(int score, TaskPriority suggested, TaskFacts task) {
        ScoredTask scored = only(ON_TRACK, task);
        assertEquals(score, scored.score());
        assertEquals(suggested, scored.suggested());
    }

    private double contribution(String factor, ActiveSprintStatus sprint, TaskFacts task) {
        return only(sprint, task).explanation().factors().stream().filter(f -> f.label().equals(factor))
                .findFirst().orElseThrow().contribution();
    }

    private ScoredTask only(ActiveSprintStatus sprint, TaskFacts task) {
        return rule.score(context(ProjectTemplate.SCRUM, sprint, task)).get(0);
    }

    private static InsightContext context(ProjectTemplate template, ActiveSprintStatus sprint, TaskFacts... tasks) {
        return new InsightContext(12, 7, "team", template, TODAY, sprint, List.of(tasks));
    }

    private static TaskFacts lowestBug(int waitingDays, Integer dueIn, Long sprintId, MilestoneFacts milestone,
                                       int blocks) {
        return task(42, TaskType.BUG, TaskPriority.LOWEST, dueIn, waitingDays, sprintId, milestone, List.of(),
                LongStream.rangeClosed(1, blocks).mapToObj(PriorityRuleTest::ref).toList());
    }

    private static TaskFacts waiting(int days) {
        return task(42, TaskType.TASK, TaskPriority.LOW, null, days, null, null, List.of(), List.of());
    }

    private static TaskFacts plain(Integer dueIn, MilestoneFacts milestone) {
        return plain(42, dueIn, milestone);
    }

    private static TaskFacts plain(long id, Integer dueIn, MilestoneFacts milestone) {
        return task(id, TaskType.TASK, TaskPriority.LOW, dueIn, 0, null, milestone, List.of(), List.of());
    }

    /** The backlog rank is the id. */
    private static TaskFacts task(long id, TaskType type, TaskPriority priority, Integer dueIn, int waitingDays,
                                  Long sprintId, MilestoneFacts milestone, List<TaskRef> blockers,
                                  List<TaskRef> blocks) {
        return new TaskFacts(id, "MOB-" + id, "Task " + id, type, priority, "To Do",
                dueIn == null ? null : TODAY.plusDays(dueIn), TODAY.minusDays(waitingDays), id, sprintId, milestone,
                blockers, blocks);
    }

    private static MilestoneFacts milestone(int targetIn, MilestoneStatus status) {
        return new MilestoneFacts(9, "Beta", TODAY.plusDays(targetIn), status);
    }

    private static List<TaskRef> refs(long... ids) {
        return LongStream.of(ids).mapToObj(PriorityRuleTest::ref).toList();
    }

    private static TaskRef ref(long id) {
        return new TaskRef(id, "MOB-" + id, "Task " + id);
    }
}
