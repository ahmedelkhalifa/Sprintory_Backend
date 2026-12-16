package team.sprintory_backend.report.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.report.dto.ProgressGroupRow;
import team.sprintory_backend.report.dto.ProgressReportResponse;
import team.sprintory_backend.report.dto.ProgressReportResponse.MilestoneRow;
import team.sprintory_backend.report.dto.ProgressReportResponse.Risks;
import team.sprintory_backend.report.repositories.ProgressReportRepository;
import team.sprintory_backend.schedule.services.ScheduleService;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.user.models.User;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** The Progress report (PMP-55, docs/reports-docs.md §4). Read-only; PMP-56 exports call it too. */
@Service
@RequiredArgsConstructor
public class ProgressReportService {

    /** Default trend: the last 30 days, today included. */
    private static final int DEFAULT_DAYS = 30;
    private static final int MAX_DAYS = 366;

    private final ProjectAccess access;
    private final ProgressReportRepository repository;
    private final SprintRepository sprints;
    private final MilestoneService milestoneService;
    private final ScheduleService scheduleService;

    /** One snapshot for the access check and every number, like the Timeline and the Time report. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProgressReportResponse progress(User actor, Long projectId, LocalDate from, LocalDate to,
                                           Long sprintId, Long milestoneId) {
        ProjectAccessResult checked = access.requireVisible(projectId, actor);
        if (checked.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        if (!checked.can(ProjectPermission.VIEW_WORK)) {
            throw new AccessDeniedException("Project permission required: VIEW_WORK");
        }
        LocalDate today = LocalDate.now();
        if (from == null && to == null) {
            to = today;
            from = today.minusDays(DEFAULT_DAYS - 1);
        } else if (from == null || to == null) {
            throw new BadRequestException("Provide both from and to, or neither.");
        } else if (from.isAfter(to)) {
            throw new BadRequestException("'from' must not be after 'to'.");
        } else if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw new BadRequestException("The date range cannot exceed 366 days.");
        }
        // A sprint of another project, or any sprint id in a Kanban project, is not found here.
        if (sprintId != null && !sprints.findProjectId(sprintId).map(projectId::equals).orElse(false)) {
            throw new ResourceNotFoundException("Sprint not found.");
        }
        // The Milestones page's own list, so both pages always show the same status and progress.
        List<MilestoneRow> milestones = milestoneService.list(actor, projectId).milestones().stream()
                .filter(m -> milestoneId == null || milestoneId.equals(m.id()))
                .map(m -> new MilestoneRow(m.id(), m.name(), m.targetDate(), m.status(), m.progress()))
                .toList();
        if (milestoneId != null && milestones.isEmpty()) {
            throw new ResourceNotFoundException("Milestone not found.");
        }

        List<ProgressGroupRow> rows = repository.totalsGroups(projectId, sprintId, milestoneId);
        List<ProgressGroupRow> byAssignee = repository.groups(projectId, sprintId, milestoneId);
        Risks risks = new Risks(
                repository.overdueCount(projectId, sprintId, milestoneId, today, BoardColumnCategory.DONE),
                repository.blockedCount(projectId, sprintId, milestoneId, BoardColumnCategory.DONE),
                scheduleService.conflicts(projectId, sprintId, milestoneId).size());
        return new ProgressReportResponse(today, from, to, sprintId, milestoneId,
                ProgressReportCalculator.summary(rows), ProgressReportCalculator.byType(rows),
                ProgressReportCalculator.byPriority(rows), ProgressReportCalculator.byAssignee(byAssignee),
                milestones, risks,
                ProgressReportCalculator.trend(
                        repository.createdPerDay(projectId, sprintId, milestoneId, from, to),
                        repository.completedPerDay(projectId, sprintId, milestoneId, from, to), from, to));
    }
}
