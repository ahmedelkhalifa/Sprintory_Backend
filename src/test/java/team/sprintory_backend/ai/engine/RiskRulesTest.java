package team.sprintory_backend.ai.engine;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.allocation.services.AllocationLoad;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.sprint.dto.BurndownResponse;
import team.sprintory_backend.sprint.models.*;

import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static team.sprintory_backend.project.models.BoardColumnCategory.*;

class RiskRulesTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 19);
    private static final Instant NOW = TODAY.atStartOfDay(ZoneOffset.UTC).toInstant();
    private static final RiskFacts.Paths PATHS = new RiskFacts.Paths("/workspaces/1/projects/1",
            "/workspaces/1/projects/1/tasks/{taskId}", "/workspaces/1/projects/1/sprints/{sprintId}",
            "/workspaces/1/projects/1/milestones/{milestoneId}");
    private final DelayRiskRule delay = new DelayRiskRule();
    private final BottleneckRule bottleneck = new BottleneckRule();

    private static RiskFacts.Work task(long id, BoardColumnCategory category, LocalDate due, List<Long> people) {
        return new RiskFacts.Work(id, "SPR-" + id, category == TODO ? 1 : 2, category, null, null, null,
                TODAY.minusDays(6), due, 1, people, 0, NOW.minus(Duration.ofDays(10)));
    }

    private static InsightContext context(List<RiskFacts.Work> tasks, Map<Long, List<Long>> blocked,
                                          List<RiskFacts.Person> people, boolean visible, ProjectTemplate template,
                                          List<RiskFacts.Column> columns, List<RiskFacts.Transition> history,
                                          List<RiskFacts.Milestone> milestones, BurndownResponse sprint) {
        return new InsightContext(1, 1, "test", template, TODAY,
                new RiskFacts(tasks, columns, milestones, people, Map.of(7L, "Sara"), visible, sprint, blocked, history, NOW, PATHS));
    }

    private static InsightContext basic(List<RiskFacts.Work> tasks, Map<Long, List<Long>> blockers) {
        return context(tasks, blockers, List.of(), false, ProjectTemplate.SCRUM, List.of(), List.of(), List.of(), null);
    }

    @Test void specifiedWeightsProduceWarningNotCritical() {
        var t = task(1, TODO, TODAY.plusDays(2), List.of(7L));
        var b = task(2, TODO, TODAY.plusDays(8), List.of(7L));
        var risk = delay.evaluate(basic(List.of(t, b), Map.of(1L, List.of(2L)))).get(0);
        assertEquals(52, risk.score());
        assertEquals(InsightSeverity.WARNING, risk.severity());
        assertEquals(2, risk.explanation().sources().size());
        assertTrue(risk.explanation().factors().stream().noneMatch(f -> f.label().contains("workload")));
        assertTrue(delay.evaluate(basic(List.of(t, task(2, DONE, TODAY.plusDays(8), List.of(7L))),
                Map.of(1L, List.of(2L)))).isEmpty());
        assertTrue(delay.evaluate(basic(List.of(task(1, TODO, null, List.of())), Map.of())).isEmpty());
    }

    @Test void workloadIsPrivateAndReassignmentUsesLowestPeak() {
        var t = task(1, TODO, TODAY.plusDays(2), List.of(7L));
        var b = task(2, TODO, TODAY.plusDays(8), List.of(7L));
        var people = List.of(person(7, "Sara", 130), person(8, "Amir", 40), person(9, "Ali", 80));
        var c = context(List.of(t,b), Map.of(1L,List.of(2L)), people, true, ProjectTemplate.SCRUM,
                List.of(), List.of(), List.of(), null);
        var risk = delay.evaluate(c).get(0);
        assertEquals(67, risk.score());
        assertTrue(risk.suggestedActions().stream().anyMatch(a -> a.label().equals("Reassign to Amir (40%)")));
        var overload = bottleneck.evaluate(c).stream().filter(i -> i.subject().id() == 7).findFirst().orElseThrow();
        assertEquals(70, overload.score());
        assertEquals(SourceType.PERSON, overload.explanation().sources().get(0).type());
        assertEquals(7L, overload.explanation().sources().get(0).id());
        var hidden = basic(List.of(t,b), Map.of(1L,List.of(2L)));
        assertTrue(bottleneck.evaluate(hidden).isEmpty());
        assertTrue(delay.evaluate(hidden).get(0).suggestedActions().stream().noneMatch(a -> a.type().equals("REASSIGN_TASK")));
        assertNotEquals(risk.key(), delay.evaluate(hidden).get(0).key());
    }

    private static RiskFacts.Person person(long id, String name, int peak) {
        return new RiskFacts.Person(id, name, List.of(new AllocationLoad.Span(TODAY, null, peak)), List.of());
    }

    @Test void inProgressAndBlockingHubAreDistinct() {
        var tasks = java.util.stream.LongStream.rangeClosed(1,4).mapToObj(i -> task(i, IN_PROGRESS, null, List.of(7L))).toList();
        var result = bottleneck.evaluate(basic(tasks, Map.of(2L,List.of(1L),3L,List.of(1L),4L,List.of(1L))));
        assertEquals(2, result.size());
        var person = result.stream().filter(i -> i.subject().type() == SubjectType.PERSON).findFirst().orElseThrow();
        assertEquals(SourceType.PERSON, person.explanation().sources().get(0).type());
        assertEquals(person.subject().id(), person.explanation().sources().get(0).id());
        assertTrue(result.stream().anyMatch(i -> i.subject().type() == SubjectType.TASK));
    }

    @Test void stuckColumnAndSustainedWipOnlyForKanban() {
        var columns = List.of(new RiskFacts.Column(2,"Review",IN_PROGRESS,2,NOW.minus(Duration.ofDays(14))),
                new RiskFacts.Column(3,"Doing",IN_PROGRESS,null,NOW.minus(Duration.ofDays(14))));
        var tasks = new ArrayList<RiskFacts.Work>();
        for (long i=1;i<=4;i++) tasks.add(new RiskFacts.Work(i,"SPR-"+i,i==4?3:2,IN_PROGRESS,null,null,null,null,null,1,
                List.of(),0,NOW.minus(Duration.ofDays(i==4?2:6))));
        var kanban = context(tasks, Map.of(), List.of(), false, ProjectTemplate.KANBAN,columns,List.of(),List.of(),null);
        assertEquals(2, bottleneck.evaluate(kanban).size());
        var scrum = context(tasks, Map.of(), List.of(), false, ProjectTemplate.SCRUM,columns,List.of(),List.of(),null);
        assertEquals(1, bottleneck.evaluate(scrum).size());
        var stuck = bottleneck.evaluate(scrum).get(0);
        var later = bottleneck.evaluate(at(scrum, TODAY, NOW.plus(Duration.ofMinutes(10)), null)).get(0);
        assertEquals(stuck.severity(), later.severity());
        assertEquals(stuck.key(), later.key());
        assertNotEquals(stuck.explanation().factors().get(0).value(), later.explanation().factors().get(0).value());
        var restored = context(tasks, Map.of(), List.of(), false, ProjectTemplate.KANBAN,columns,
                List.of(new RiskFacts.Transition(1,null,null,NOW.minus(Duration.ofDays(1)),true)),List.of(),null);
        assertTrue(bottleneck.evaluate(restored).stream().noneMatch(i -> i.title().startsWith("WIP")));
    }

    @Test void sprintRiskAndUnassignedSprintWork() {
        var sprint = new BurndownResponse(12L,"Sprint 1",SprintStatus.ACTIVE,TODAY.minusDays(6),TODAY.plusDays(4),null,TODAY,
                BurndownUnit.POINTS,BurndownDays.WORKING,true,List.of(),List.of(),List.of(),List.of(),
                new BurndownResponse.Summary(20L,20L,0L,5L,15L,2,0L),BurndownStatus.BEHIND);
        var task = new RiskFacts.Work(1,"SPR-1",1,TODO,null,12L,null,null,null,1,List.of(),0,NOW);
        var c = context(List.of(task),Map.of(),List.of(),false,ProjectTemplate.SCRUM,List.of(),List.of(),List.of(),sprint);
        assertEquals(SubjectType.SPRINT,delay.evaluate(c).get(0).subject().type());
        assertTrue(bottleneck.evaluate(c).stream().anyMatch(i -> i.title().contains("unassigned")));
    }

    @Test void milestoneUsesExistingProgressAndElapsedTime() {
        var tasks = new ArrayList<RiskFacts.Work>();
        for (long i=1;i<=5;i++) tasks.add(new RiskFacts.Work(i,"SPR-"+i,1,i==1?DONE:TODO,null,null,10L,
                TODAY.minusDays(15),null,1,List.of(),0,NOW));
        var c = context(tasks,Map.of(),List.of(),false,ProjectTemplate.SCRUM,List.of(),List.of(),
                List.of(new RiskFacts.Milestone(10,"Release",TODAY.plusDays(10))),null);
        var risk = delay.evaluate(c).get(0);
        assertEquals(SubjectType.MILESTONE,risk.subject().type());
        assertEquals(40,risk.score());
        assertTrue(InsightKeys.valid(risk.key()));
        var factors = risk.explanation().factors();
        assertEquals(20, factors.get(0).value());
        assertEquals(60L, factors.get(1).value());
        assertEquals(40.0, factors.get(2).value());
        assertEquals(0, factors.get(3).value());
        var tomorrow = delay.evaluate(at(c, TODAY.plusDays(1), NOW.plus(Duration.ofDays(1)), null)).get(0);
        assertEquals(risk.severity(), tomorrow.severity());
        assertEquals(risk.key(), tomorrow.key());
        assertNotEquals(risk.score(), tomorrow.score());
    }


    @Test void overdueAssignedUnblockedTaskIsAlwaysAWarning() {
        var task = task(1, IN_PROGRESS, TODAY.minusDays(20), List.of(7L));
        var risk = delay.evaluate(basic(List.of(task), Map.of())).get(0);
        assertEquals(40, risk.score());
        assertEquals(InsightSeverity.WARNING, risk.severity());
        assertEquals(40.0, risk.explanation().factors().stream().mapToDouble(InsightFactor::contribution).sum());
        assertTrue(risk.explanation().factors().stream().anyMatch(f -> f.label().contains("Overdue minimum")));
    }

    @Test void sameTaskFactsTomorrowKeepKeyButChangingDueDateDoesNot() {
        var task = task(1, TODO, TODAY.plusDays(5), List.of(7L));
        var blocker = task(2, TODO, TODAY.plusDays(8), List.of(7L));
        var c = basic(List.of(task, blocker), Map.of(1L, List.of(2L)));
        var risk = delay.taskRisks(c).get(0);
        var tomorrow = delay.taskRisks(at(c, TODAY.plusDays(1), NOW.plus(Duration.ofDays(1)), null)).get(0);
        assertEquals(risk.severity(), tomorrow.severity());
        assertEquals(risk.key(), tomorrow.key());
        assertNotEquals(risk.explanation().factors().get(0).value(), tomorrow.explanation().factors().get(0).value());
        var changed = basic(List.of(task(1, TODO, TODAY.plusDays(4), List.of(7L)), blocker), Map.of(1L, List.of(2L)));
        assertNotEquals(risk.key(), delay.taskRisks(changed).get(0).key());
    }

    @Test void severityTransitionCreatesNewKeyEvenWithIdenticalTaskFacts() {
        var task = task(1, TODO, TODAY.plusDays(3), List.of());
        var blocker = task(2, TODO, TODAY.plusDays(8), List.of(7L));
        var people = List.of(person(7, "Sara", 130));
        // Add an assigned overloaded task with two carry-overs: 18+25+15+10 = 68;
        // it rises to 77 when the same due date is two days away.
        var overloaded = new RiskFacts.Work(task.id(), task.label(), task.columnId(), task.category(),
                null, null, null, task.start(), task.due(), 1, List.of(7L), 2, task.created());
        var c = context(List.of(overloaded, blocker), Map.of(1L, List.of(2L)), people, true,
                ProjectTemplate.SCRUM, List.of(), List.of(), List.of(), null);
        var before = delay.taskRisks(c).get(0);
        var after = delay.taskRisks(at(c, TODAY.plusDays(1), NOW.plus(Duration.ofDays(1)), null)).get(0);
        assertEquals(InsightSeverity.WARNING, before.severity());
        assertEquals(InsightSeverity.CRITICAL, after.severity());
        assertNotEquals(before.key(), after.key());
    }

    @Test void sprintDaysLeftDoNotInvalidateDismissalWithinSameSeverity() {
        var sprint = sprintOn(TODAY, 3);
        var c = context(List.of(), Map.of(), List.of(), false, ProjectTemplate.SCRUM,
                List.of(), List.of(), List.of(), sprint);
        var before = delay.evaluate(c).get(0);
        var tomorrow = TODAY.plusDays(1);
        var after = delay.evaluate(at(c, tomorrow, NOW.plus(Duration.ofDays(1)), sprintOn(tomorrow, 2))).get(0);
        assertEquals(before.severity(), after.severity());
        assertEquals(before.key(), after.key());
        assertNotEquals(before.explanation().factors().get(2).value(), after.explanation().factors().get(2).value());
    }

    private static BurndownResponse sprintOn(LocalDate today, int daysLeft) {
        return new BurndownResponse(12L, "Sprint 1", SprintStatus.ACTIVE, TODAY.minusDays(6),
                TODAY.plusDays(4), null, today, BurndownUnit.POINTS, BurndownDays.WORKING, true,
                List.of(), List.of(), List.of(), List.of(),
                new BurndownResponse.Summary(20L, 20L, 0L, 5L, 15L, daysLeft, 0L), BurndownStatus.BEHIND);
    }

    private static InsightContext at(InsightContext c, LocalDate today, Instant now, BurndownResponse sprint) {
        var f = c.risks();
        return new InsightContext(c.projectId(), c.workspaceId(), c.workspaceSlug(), c.template(), today,
                new RiskFacts(f.tasks(), f.columns(), f.milestones(), f.people(), f.personNames(),
                        f.workloadVisible(), sprint, f.blockers(), f.history(), now, f.paths()));
    }

    @Test void timeThresholdsAndScoreBounds() {
        assertEquals(100.0,DelayRiskRule.time(-1,TODO));
        assertEquals(90.0,DelayRiskRule.time(2,TODO));
        assertEquals(60.0,DelayRiskRule.time(5,TODO));
        assertEquals(0.0,DelayRiskRule.time(20,IN_PROGRESS));
        assertEquals(100,RiskScoring.clamp(150));
    }
}
