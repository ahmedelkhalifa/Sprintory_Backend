package team.sprintory_backend.project.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.audit.models.*;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.notification.models.NotificationType;
import team.sprintory_backend.notification.models.NotificationChannel;
import team.sprintory_backend.notification.services.*;
import team.sprintory_backend.project.dto.*;
import team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.project.repositories.*;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.services.SprintCapacityCalculator;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskHistoryField;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.task.services.TaskStatusHistoryService;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.services.WorkspaceAccess;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;

import static team.sprintory_backend.project.models.ProjectLifecycleState.*;

@Service
@RequiredArgsConstructor
public class ProjectLifecycleService {
    private final ProjectAccess access;
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;
    private final SprintRepository sprints;
    private final ProjectClosureRepository summaries;
    private final team.sprintory_backend.project.handover.HandoverJobRepository handovers;
    private final TaskStatusHistoryService history;
    private final AuditLogService audit;
    private final NotificationService notifications;
    private final NotificationPreferenceService preferences;
    private final NotificationEmails emails;
    private final org.springframework.context.ApplicationEventPublisher events;

    @Transactional
    public ProjectResponse complete(User actor, Long projectId, CompleteProjectRequest request) {
        var checked = manage(actor, projectId);
        Project project = checked.project();
        requireState(project, ACTIVE);
        noActiveSprint(project);
        if (request == null || request.openTasks() == null) throw new BadRequestException("Choose how to close open tasks.");
        Instant now = Instant.now();
        List<Task> rows = tasks.findForClosure(projectId);
        if (request.openTasks() == CompleteProjectRequest.OpenTasks.CLOSE_AS_WONT_DO) {
            for (Task task : rows) {
                if (delivered(task) || task.isClosedAsWontDo()) continue;
                task.setClosedAsWontDo(true);
                history.recordChange(task, TaskHistoryField.RESOLUTION, null, "Won't do", actor);
            }
        }
        summaries.append(snapshot(project, actor, request, now, rows));
        project.setClosedAt(now);
        return transition(checked, actor, COMPLETED, null);
    }

    @Transactional
    public ProjectResponse archive(User actor, Long projectId, ArchiveProjectRequest request) {
        var checked = manage(actor, projectId);
        Project project = checked.project();
        if (project.getLifecycleStatus() == ARCHIVED) throw conflict("Project is already archived.");
        noActiveSprint(project);
        String reason = request == null ? null : normalize(request.reason());
        project.setArchivedFrom(project.getLifecycleStatus());
        project.setArchiveReason(reason);
        Instant now = Instant.now();
        project.setArchivedAt(now);
        if (project.getLifecycleStatus() == ACTIVE) project.setClosedAt(now);
        return transition(checked, actor, ARCHIVED, reason);
    }

    @Transactional
    public ProjectResponse restore(User actor, Long projectId) {
        var checked = manage(actor, projectId);
        Project project = checked.project();
        requireState(project, ARCHIVED);
        // Pre-PMP-186 archived projects had no predecessor recorded; migration chooses ACTIVE.
        ProjectLifecycleState previous = project.getArchivedFrom() == COMPLETED ? COMPLETED : ACTIVE;
        String reason = project.getArchiveReason();
        project.setArchivedFrom(null);
        project.setArchiveReason(null);
        project.setArchivedAt(null);
        if (previous == ACTIVE) project.setClosedAt(null);
        return transition(checked, actor, previous, reason);
    }

    @Transactional
    public ProjectResponse reopen(User actor, Long projectId) {
        var checked = manage(actor, projectId);
        Project project = checked.project();
        requireState(project, COMPLETED);
        // Reopening returns the unshipped work to its original workflow columns. Past summaries
        // and task history still show exactly what was closed as Won't do.
        for (Task task : tasks.findForClosure(projectId)) {
            if (!task.isClosedAsWontDo()) continue;
            task.setClosedAsWontDo(false);
            history.recordChange(task, TaskHistoryField.RESOLUTION, "Won't do", null, actor);
        }
        handovers.invalidateForReopen(projectId);
        project.setClosedAt(null);
        return transition(checked, actor, ACTIVE, null);
    }

    @Transactional(readOnly = true)
    public List<Long> history(User actor, Long projectId) {
        access.require(projectId, actor, ProjectPermission.VIEW_WORK);
        return summaries.ids(projectId);
    }

    @Transactional(readOnly = true)
    public ProjectClosureSummary.Saved summary(User actor, Long projectId, Long summaryId) {
        access.require(projectId, actor, ProjectPermission.VIEW_WORK);
        return (summaryId == null ? summaries.latest(projectId) : summaries.find(projectId, summaryId))
                .orElseThrow(() -> new ResourceNotFoundException("Closure summary not found."));
    }

    private ProjectAccessResult manage(User actor, Long projectId) {
        // Lock before loading the entity or membership; every ordinary mutation uses the same lock.
        projects.lockLifecycleState(projectId).orElseThrow(() -> new ResourceNotFoundException("Project not found."));
        var checked = access.require(projectId, actor, ProjectPermission.ARCHIVE_PROJECT);
        WorkspaceAccess.requireNotArchived(checked.workspaceMember());
        return checked;
    }

    private void noActiveSprint(Project project) {
        if (project.getTemplate() == ProjectTemplate.SCRUM
                && sprints.findFirstByProjectIdAndStatus(project.getId(), SprintStatus.ACTIVE).isPresent()) {
            throw conflict("Complete the active sprint first.");
        }
    }

    private ProjectResponse transition(ProjectAccessResult checked, User actor, ProjectLifecycleState target, String reason) {
        Project project = checked.project();
        ProjectLifecycleState old = project.getLifecycleStatus();
        project.setLifecycleStatus(target);
        projects.saveAndFlush(project);
        events.publishEvent(new team.sprintory_backend.notification.events.ProjectLifecycleChanged(project, actor, old, target));
        audit.record(project.getWorkspace(), actor, AuditAction.PROJECT_LIFECYCLE_CHANGED, AuditTarget.project(project), project,
                AuditChange.of("status", old.name(), target.name()),
                AuditChange.of("archiveReason", old == ARCHIVED ? reason : null, target == ARCHIVED ? reason : null));
        NotificationSubject subject = NotificationSubject.project(project, actor);
        String message = project.getName() + ": " + old.name() + " → " + target.name() + ".";
        for (Long recipient : members.findUserIdsByProjectId(project.getId())) {
            if (recipient.equals(actor.getId())) continue;
            // Lifecycle notices are essential even after ordinary project notifications stop.
            notifications.create(recipient, NotificationType.PROJECT_LIFECYCLE_CHANGED, subject, message, null);
            if (preferences.isEnabled(recipient, NotificationType.PROJECT_LIFECYCLE_CHANGED.category(), NotificationChannel.EMAIL))
                emails.queue(recipient, NotificationType.PROJECT_LIFECYCLE_CHANGED, subject, message, null);
        }
        return ProjectResponse.from(project, checked.projectMember() == null ? Set.of() : checked.projectMember().getRoles(), checked.permissions());
    }

    private ProjectClosureSummary snapshot(Project project, User actor, CompleteProjectRequest request, Instant now, List<Task> rows) {
        List<ProjectClosureSummary.TaskResult> result = rows.stream().map(task -> new ProjectClosureSummary.TaskResult(
                task.getId(), task.getKey(), task.getTitle(), task.getParent() == null ? null : task.getParent().getId(),
                task.getStatus().getName(), delivered(task), task.isClosedAsWontDo())).toList();
        List<ProjectClosureSummary.Member> people = members.findAllWithUserAndRolesByProjectId(project.getId()).stream()
                .sorted(Comparator.comparing(pm -> pm.getUser().getId()))
                .map(pm -> new ProjectClosureSummary.Member(pm.getUser().getId(), AuditTarget.displayName(pm.getUser()), Set.copyOf(pm.getRoles()))).toList();
        List<Sprint> all = sprints.findByProjectIdOrderByNumberAsc(project.getId());
        List<ProjectClosureSummary.SprintResult> sprintRows = all.stream().map(s -> new ProjectClosureSummary.SprintResult(
                s.getId(), s.getName(), s.getStatus(), s.getStartDate(), s.getEndDate(), s.getCompletedAt(),
                s.getCommittedPoints(), s.getCompletedPoints())).toList();
        List<Integer> lastThree = all.stream().filter(s -> s.getStatus() == SprintStatus.COMPLETED && s.getCompletedPoints() != null)
                .sorted(Comparator.comparing(Sprint::getCompletedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Sprint::getId, Comparator.reverseOrder()))
                .limit(3).map(Sprint::getCompletedPoints).toList();
        return new ProjectClosureSummary(project.getId(), project.getKey(), project.getName(), project.getTemplate(),
                project.getCreatedAt() == null ? null : project.getCreatedAt().toLocalDate(), now.atOffset(ZoneOffset.UTC).toLocalDate(),
                now, actor.getId(), AuditTarget.displayName(actor), request.openTasks(), normalize(request.lessonsLearned()), people,
                count(result, false, true), count(result, false, false), count(result, true, true), count(result, true, false),
                result, sprintRows, SprintCapacityCalculator.average(lastThree), lastThree.size());
    }

    private static long count(List<ProjectClosureSummary.TaskResult> tasks, boolean child, boolean delivered) {
        return tasks.stream().filter(task -> (task.parentTaskId() != null) == child && task.delivered() == delivered).count();
    }
    private static boolean delivered(Task task) {
        return task.getStatus().getCategory() == BoardColumnCategory.DONE && !task.isClosedAsWontDo();
    }
    private static void requireState(Project project, ProjectLifecycleState state) {
        if (project.getLifecycleStatus() != state) throw conflict("Project must be " + state.name().toLowerCase(Locale.ROOT) + ".");
    }
    private static ProjectLifecycleConflictException conflict(String message) { return new ProjectLifecycleConflictException(message); }
    private static String normalize(String value) { return value == null || value.isBlank() ? null : value.strip(); }
}
