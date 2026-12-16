package team.sprintory_backend.schedule.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.schedule.api.ScheduleFilters;
import team.sprintory_backend.schedule.dto.ScheduleConflict;
import team.sprintory_backend.schedule.dto.ScheduleConflictDetail;
import team.sprintory_backend.schedule.dto.ScheduleConflictType;
import team.sprintory_backend.schedule.dto.ScheduleDependency;
import team.sprintory_backend.schedule.dto.ScheduleMilestone;
import team.sprintory_backend.schedule.dto.ScheduleResponse;
import team.sprintory_backend.schedule.dto.ScheduleTask;
import team.sprintory_backend.schedule.dto.UnscheduledTask;
import team.sprintory_backend.schedule.repositories.ScheduleRepository;
import team.sprintory_backend.user.models.User;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ScheduleService {
    private final ProjectAccess access;
    private final ScheduleRepository repository;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ScheduleResponse get(User user, Long projectId, ScheduleFilters filters) {
        ProjectAccessResult checked = access.requireVisible(projectId, user);
        if (checked.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        if (!checked.can(ProjectPermission.VIEW_WORK)) throw new AccessDeniedException("Project permission required: VIEW_WORK");
        filters.validate();
        // Project-wide like the unscheduled panel: the filters narrow task rows, never the diamonds.
        Graph graph = load(projectId);
        List<ScheduleMilestone> milestones = graph.milestones();
        List<ScheduleTask> all = graph.tasks();
        Map<Long, ScheduleTask> index = graph.index();
        List<ScheduleDependency> links = graph.links();

        List<ScheduleTask> scheduled = all.stream().filter(ScheduleTask::scheduled).toList();
        LocalDate earliest = scheduled.stream().map(ScheduleTask::startDate).min(LocalDate::compareTo).orElse(null);
        LocalDate latest = scheduled.stream().map(ScheduleTask::dueDate).max(LocalDate::compareTo).orElse(null);
        List<ScheduleTask> visible = scheduled.stream().filter(filters::matches).toList();
        Set<Long> visibleIds = new HashSet<>();
        visible.forEach(row -> visibleIds.add(row.id()));
        List<ScheduleDependency> arrows = links.stream()
                .filter(link -> visibleIds.contains(link.blockerId()) && visibleIds.contains(link.blockedId())).toList();
        // Evaluate the full graph first; a filter cannot make a visible task appear conflict-free.
        List<ScheduleConflict> conflicts = ScheduleConflicts.find(all, links, milestones).stream()
                .filter(conflict -> conflict.taskIds().stream().anyMatch(visibleIds::contains)).toList();
        boolean canEdit = checked.can(ProjectPermission.EDIT_TASKS)
                && checked.project().getLifecycleStatus() == ProjectLifecycleState.ACTIVE
                && !checked.workspaceMember().getWorkspace().isArchived();
        return new ScheduleResponse(LocalDate.now(), earliest, latest, canEdit, true, visible, arrows,
                milestones, conflicts, unscheduled(all, links, index));
    }

    /**
     * The Timeline's conflicts, found over the whole project so a filter never hides one, then kept
     * when they involve a task of the given sprint and milestone (null = any). The Progress report
     * (PMP-55) and the health card (PMP-57) count these, so their numbers match the Timeline. No
     * access check: the caller has authorized the read.
     */
    @Transactional(readOnly = true)
    public List<ScheduleConflict> conflicts(Long projectId, Long sprintId, Long milestoneId) {
        Graph graph = load(projectId);
        return ScheduleConflicts.find(graph.tasks(), graph.links(), graph.milestones()).stream()
                .filter(conflict -> conflict.taskIds().stream().map(graph.index()::get).anyMatch(task ->
                        (sprintId == null || sprintId.equals(task.sprintId()))
                                && (milestoneId == null || milestoneId.equals(task.milestoneId()))))
                .toList();
    }

    /**
     * The conflicts a top-level task would get with new dates (and the category of the column it
     * ends up in) that it does not have now (docs/schedule-docs.md §5). Same rules as the Timeline,
     * on either side of a dependency. A conflict is the same when its type, dependency and
     * milestone are. Runs inside the task update, before the task changes; no access check.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<ScheduleConflictDetail> newConflicts(Long projectId, Long taskId, LocalDate startDate,
                                                     LocalDate dueDate, BoardColumnCategory category) {
        Graph graph = load(projectId);
        ScheduleTask now = graph.index().get(taskId);
        ScheduleTask moved = new ScheduleTask(now.id(), now.key(), now.title(), startDate, dueDate, category,
                now.statusId(), now.statusName(), now.type(), now.assigneeId(), now.assignee(), now.sprintId(),
                now.milestoneId());
        List<ScheduleTask> after = graph.tasks().stream().map(row -> row.id().equals(taskId) ? moved : row).toList();
        Set<ConflictKey> existing = new HashSet<>();
        for (ScheduleConflict conflict : ScheduleConflicts.find(graph.tasks(), graph.links(), graph.milestones())) {
            if (conflict.taskIds().contains(taskId)) existing.add(ConflictKey.of(conflict));
        }
        Map<Long, ScheduleTask> rows = new HashMap<>(graph.index());
        rows.put(taskId, moved);
        Map<Long, ScheduleMilestone> milestones = new HashMap<>();
        graph.milestones().forEach(milestone -> milestones.put(milestone.id(), milestone));
        return ScheduleConflicts.find(after, graph.links(), graph.milestones()).stream()
                .filter(conflict -> conflict.taskIds().contains(taskId) && !existing.contains(ConflictKey.of(conflict)))
                .map(conflict -> detail(conflict, rows, milestones))
                .toList();
    }

    private record ConflictKey(ScheduleConflictType type, Long dependencyId, Long milestoneId) {
        static ConflictKey of(ScheduleConflict conflict) {
            return new ConflictKey(conflict.type(), conflict.dependencyId(), conflict.milestoneId());
        }
    }

    /** A dependency conflict's task ids are [blocker, blocked]; a milestone conflict has its milestone. */
    private static ScheduleConflictDetail detail(ScheduleConflict conflict, Map<Long, ScheduleTask> rows,
                                                 Map<Long, ScheduleMilestone> milestones) {
        ScheduleConflictDetail.Blocker blocker = null;
        ScheduleConflictDetail.Blocked blocked = null;
        ScheduleConflictDetail.Milestone milestone = null;
        if (conflict.type() == ScheduleConflictType.DEPENDENCY) {
            ScheduleTask first = rows.get(conflict.taskIds().get(0)), second = rows.get(conflict.taskIds().get(1));
            blocker = new ScheduleConflictDetail.Blocker(first.id(), first.key(), first.title(), first.dueDate());
            blocked = new ScheduleConflictDetail.Blocked(second.id(), second.key(), second.title(), second.startDate());
        } else {
            ScheduleMilestone target = milestones.get(conflict.milestoneId());
            milestone = new ScheduleConflictDetail.Milestone(target.id(), target.name(), target.targetDate());
        }
        return new ScheduleConflictDetail(conflict.type(), conflict.taskIds(), conflict.dependencyId(),
                conflict.milestoneId(), conflict.message(), blocker, blocked, milestone);
    }

    /** The project's live top-level tasks (by id too), the links between them, and its milestones. */
    private record Graph(List<ScheduleTask> tasks, Map<Long, ScheduleTask> index,
                         List<ScheduleDependency> links, List<ScheduleMilestone> milestones) {
    }

    private Graph load(Long projectId) {
        List<ScheduleTask> tasks = repository.findRows(projectId);
        Map<Long, ScheduleTask> index = new HashMap<>();
        for (ScheduleTask row : tasks) index.put(row.id(), row);
        // Links to deleted tasks are kept in the table; only links between live tasks count.
        List<ScheduleDependency> links = repository.findLinks(projectId).stream()
                .filter(link -> index.containsKey(link.blockerId()) && index.containsKey(link.blockedId())).toList();
        return new Graph(tasks, index, links, repository.findMilestones(projectId));
    }

    private static List<UnscheduledTask> unscheduled(List<ScheduleTask> all, List<ScheduleDependency> links,
                                                     Map<Long, ScheduleTask> index) {
        Map<Long, List<String>> incoming = new HashMap<>(), outgoing = new HashMap<>();
        for (ScheduleDependency link : links) {
            incoming.computeIfAbsent(link.blockedId(), id -> new ArrayList<>()).add(index.get(link.blockerId()).key());
            outgoing.computeIfAbsent(link.blockerId(), id -> new ArrayList<>()).add(index.get(link.blockedId()).key());
        }
        return all.stream().filter(row -> !row.scheduled()).map(row -> {
            List<String> blockers = incoming.getOrDefault(row.id(), List.of());
            List<String> blocked = outgoing.getOrDefault(row.id(), List.of());
            List<String> parts = new ArrayList<>();
            if (!blockers.isEmpty()) parts.add("blocked by " + String.join(", ", blockers));
            if (!blocked.isEmpty()) parts.add("blocks " + String.join(", ", blocked));
            String hint = parts.isEmpty() ? null : String.join("; ", parts) + ", set dates to see it on the chart";
            return new UnscheduledTask(row.id(), row.key(), row.title(), row.type(), row.statusCategory(),
                    row.statusId(), row.statusName(), row.assigneeId(), row.assignee(), row.sprintId(), row.milestoneId(),
                    List.copyOf(blockers), List.copyOf(blocked), hint, row.assignees());
        }).toList();
    }
}
