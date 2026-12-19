package team.sprintory_backend.ai.engine;

import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.sprint.dto.BurndownResponse;
import team.sprintory_backend.allocation.services.AllocationLoad;

import java.time.*;
import java.util.*;

/** Immutable, caller-scoped inputs; never expose entities or allocation details from other projects. */
public record RiskFacts(List<Work> tasks, List<Column> columns, List<Milestone> milestones,
                        List<Person> people, Map<Long, String> personNames, boolean workloadVisible, BurndownResponse sprint,
                        Map<Long, List<Long>> blockers, List<Transition> history, Instant now, Paths paths) {
    public static final RiskFacts EMPTY = new RiskFacts(List.of(), List.of(), List.of(), List.of(),
            Map.of(), false, null, Map.of(), List.of(), Instant.EPOCH, new Paths("", "", "", ""));
    public RiskFacts {
        tasks = List.copyOf(tasks);
        columns = List.copyOf(columns);
        milestones = List.copyOf(milestones);
        people = List.copyOf(people);
        personNames = Map.copyOf(personNames);
        var copied = new HashMap<Long, List<Long>>();
        blockers.forEach((id, ids) -> copied.put(id, List.copyOf(ids)));
        blockers = Map.copyOf(copied);
        history = List.copyOf(history);
    }
    public record Work(long id, String label, long columnId, BoardColumnCategory category, Long parentId,
                       Long sprintId, Long milestoneId, LocalDate start, LocalDate due, int points,
                       List<Long> assignees, int carried, Instant created) {
        public Work { assignees = assignees.stream().sorted().toList(); }
        public boolean open() { return category != BoardColumnCategory.DONE; }
        public boolean topLevel() { return parentId == null; }
    }
    public record Column(long id, String name, BoardColumnCategory category, Integer limit, Instant changed) {}
    public record Milestone(long id, String name, LocalDate target) {}
    public record Person(long id, String name, List<AllocationLoad.Span> here, List<AllocationLoad.Span> other) {
        public Person { here = List.copyOf(here); other = List.copyOf(other); }
        public int peak(LocalDate from, LocalDate to) {
            return AllocationLoad.peak(here, other, from, to).total();
        }
    }
    /** Legacy history identifies columns by their display names. A restore breaks continuity. */
    public record Transition(long taskId, String from, String to, Instant at, boolean restored) {}
    public record Paths(String project, String task, String sprint, String milestone) {
        public InsightSource task(Work work) {
            return new InsightSource(SourceType.TASK, work.id(), work.label(), task.replace("{taskId}", "" + work.id()));
        }
        public InsightSource sprint(BurndownResponse value) {
            return new InsightSource(SourceType.SPRINT, value.sprintId(), value.sprintName(),
                    sprint.replace("{sprintId}", "" + value.sprintId()));
        }
        public InsightSource milestone(Milestone value) {
            return new InsightSource(SourceType.MILESTONE, value.id(), value.name(),
                    milestone.replace("{milestoneId}", "" + value.id()));
        }
        public InsightSource aggregate(SourceType type, long id, String label) {
            return new InsightSource(type, id, label, project);
        }
    }
}
