package team.sprintory_backend.report.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.report.dto.ReportTask;
import team.sprintory_backend.report.dto.SprintReportResponse;
import team.sprintory_backend.report.dto.SprintTaskRow;
import team.sprintory_backend.report.repositories.SprintReportRepository;
import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintCommitment;
import team.sprintory_backend.sprint.models.SprintOutcome;
import team.sprintory_backend.sprint.models.SprintScopeChange;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.repositories.SprintCommitmentRepository;
import team.sprintory_backend.sprint.repositories.SprintOutcomeRepository;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.repositories.SprintScopeChangeRepository;
import team.sprintory_backend.user.models.User;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Sprint report (PMP-55, docs/reports-docs.md §5). Read-only; PMP-56 exports call it too. */
@Service
@RequiredArgsConstructor
public class SprintReportService {
    private static final String NOT_FOUND = "Sprint not found.";

    private final ProjectAccess access;
    private final SprintRepository sprints;
    private final SprintCommitmentRepository commitments;
    private final SprintScopeChangeRepository scopeChanges;
    private final SprintOutcomeRepository outcomes;
    private final SprintReportRepository repository;

    /** One snapshot for the access check and every number, like the Progress report. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SprintReportResponse report(User actor, Long sprintId) {
        Sprint sprint = sprints.findById(sprintId).orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        ProjectAccessResult checked = access.requireVisible(sprint.getProject().getId(), actor);
        if (checked.projectMember() == null) throw new ResourceNotFoundException(NOT_FOUND);
        if (!checked.can(ProjectPermission.VIEW_WORK)) {
            throw new AccessDeniedException("Project permission required: VIEW_WORK");
        }
        // As the burndown: a planned sprint has nothing to report yet.
        if (sprint.getStatus() == SprintStatus.PLANNED) throw new SprintConflictException("Sprint has not started.");

        List<SprintCommitment> start = commitments.findBySprintIdOrderByPositionAsc(sprintId);
        List<SprintScopeChange> changes = scopeChanges.findBySprintIdOrderByChangedAtAscIdAsc(sprintId);
        List<SprintOutcome> end = outcomes.findBySprintIdOrderByPositionAsc(sprintId);
        List<SprintTaskRow> live = sprint.getStatus().isEnded() ? List.of() : repository.liveTasks(sprintId);

        // Every task the report can list, read in one query.
        Set<Long> ids = new HashSet<>();
        start.forEach(c -> ids.add(c.getTaskId()));
        changes.forEach(c -> ids.add(c.getTaskId()));
        end.forEach(o -> ids.add(o.getTaskId()));
        live.forEach(row -> ids.add(row.taskId()));
        Map<Long, ReportTask> tasks = new HashMap<>();
        repository.taskSummaries(ids).forEach(task -> tasks.put(task.taskId(), task));

        return SprintReportCalculator.build(sprint, start, changes, end, live, tasks, LocalDate.now());
    }
}
