package team.sprintory_backend.ai.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.engine.RiskFacts;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.services.WorkloadService;
import team.sprintory_backend.dependency.repositories.DependencyRepository;
import team.sprintory_backend.milestone.repositories.MilestoneRepository;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectBoardColumnRepository;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.sprint.models.*;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.models.*;
import team.sprintory_backend.task.repositories.*;
import team.sprintory_backend.user.models.User;

import java.time.*;
import java.util.*;

/** All reads join the caller's snapshot transaction. No queries inside the rule loops. */
@Component
@RequiredArgsConstructor
public class RiskFactsLoader {
    private final TaskRepository tasks;
    private final TaskHistoryRepository history;
    private final ProjectBoardColumnRepository columns;
    private final MilestoneRepository milestones;
    private final DependencyRepository dependencies;
    private final WorkloadService workload;
    private final SprintRepository sprints;
    private final SprintService sprintService;

    @Value("${app.notifications.project-path}") private String projectPath;
    @Value("${app.notifications.task-path}") private String taskPath;
    @Value("${app.integrations.calendar.sprint-path}") private String sprintPath;
    @Value("${app.integrations.calendar.milestone-path}") private String milestonePath;

    public RiskFacts load(ProjectAccessResult access, User user, LocalDate today, boolean full) {
        return load(access, user, today, full, true);
    }

    /** Shared summaries must not load or score any allocation data, regardless of the caller. */
    public RiskFacts load(ProjectAccessResult access, User user, LocalDate today, boolean full, boolean allowWorkload) {
        long id = access.project().getId();
        Instant now = Instant.now();
        var rows = tasks.findRiskTasks(id);
        var names = new HashMap<Long, String>();
        rows.forEach(t -> t.getAssignees().forEach(a -> names.put(a.getId(),
                team.sprintory_backend.audit.models.AuditTarget.displayName(a))));
        var work = rows.stream().map(t -> new RiskFacts.Work(
                t.getId(), t.getKey() + " " + t.getTitle(), t.getStatus().getId(), t.getStatus().getCategory(),
                t.getParent() == null ? null : t.getParent().getId(),
                t.getSprint() == null ? null : t.getSprint().getId(),
                t.getMilestone() == null ? null : t.getMilestone().getId(), t.getStartDate(), t.getDueDate(),
                t.getEstimate() == null ? 0 : t.getEstimate(), t.orderedAssignees().stream().map(User::getId).toList(),
                t.getCarryOverCount(), instant(t.getCreatedAt()))).toList();
        // The live tasks and project links already contain the answer. Avoid a large IN-clause
        // over all task ids (the same bulk approach as InsightContextLoader).
        var openIds = new HashSet<Long>();
        var subjects = new HashSet<Long>();
        work.stream().filter(RiskFacts.Work::open).forEach(t -> {
            openIds.add(t.id());
            if (t.topLevel()) subjects.add(t.id());
        });
        var blockers = new HashMap<Long, List<Long>>();
        for (var link : dependencies.findByProjectIdOrderByIdAsc(id)) {
            if (openIds.contains(link.getBlockerId()) && subjects.contains(link.getBlockedId())) {
                blockers.computeIfAbsent(link.getBlockedId(), ignored -> new ArrayList<>()).add(link.getBlockerId());
            }
        }
        blockers.replaceAll((key, values) -> values.stream().distinct().sorted().toList());
        boolean visible = allowWorkload && WorkloadService.scope(access) == AllocationScope.ALL;
        LocalDate until = work.stream().filter(t -> t.open() && t.topLevel() && t.due() != null)
                .map(RiskFacts.Work::due).max(Comparator.naturalOrder()).orElse(today);
        if (until.isBefore(today.plusDays(13))) until = today.plusDays(13);
        var people = visible ? workload.riskPeople(access, user, today, until).stream()
                .map(p -> new RiskFacts.Person(p.id(), p.name(), p.here(), p.other())).toList() : List.<RiskFacts.Person>of();
        var cols = full ? columns.findByBoardProjectIdOrderByPositionAscIdAsc(id).stream()
                .map(c -> new RiskFacts.Column(c.getId(), c.getName(), c.getCategory(), c.getWipLimit(),
                        instant(c.getUpdatedAt() == null ? c.getCreatedAt() : c.getUpdatedAt()))).toList() : List.<RiskFacts.Column>of();
        var ms = full ? milestones.findListByProjectId(id).stream()
                .map(m -> new RiskFacts.Milestone(m.getId(), m.getName(), m.getTargetDate())).toList() : List.<RiskFacts.Milestone>of();
        var moves = full ? history.riskHistory(id, now.minus(Duration.ofDays(14))).stream()
                .map(row -> new RiskFacts.Transition(((Number) row[0]).longValue(), (String) row[1],
                        (String) row[2], (Instant) row[3], row[4] == TaskHistoryType.RESTORED)).toList()
                : List.<RiskFacts.Transition>of();
        var sprint = full && access.project().getTemplate() == ProjectTemplate.SCRUM
                ? sprints.findFirstByProjectIdAndStatus(id, SprintStatus.ACTIVE)
                .map(s -> sprintService.burndown(user, s.getId(), BurndownUnit.POINTS, BurndownDays.WORKING)).orElse(null)
                : null;
        return new RiskFacts(work, cols, ms, people, names, visible, sprint, blockers, moves, now,
                new RiskFacts.Paths(fill(projectPath, access), fill(taskPath, access), fill(sprintPath, access),
                        fill(milestonePath, access)));
    }

    private static String fill(String path, ProjectAccessResult access) {
        return path.replace("{workspaceId}", access.project().getWorkspace().getId().toString())
                .replace("{projectId}", access.project().getId().toString());
    }

    private static Instant instant(LocalDateTime value) {
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toInstant();
    }
}
