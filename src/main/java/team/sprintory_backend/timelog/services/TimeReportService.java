package team.sprintory_backend.timelog.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.timelog.dto.TimeReportFilter;
import team.sprintory_backend.timelog.dto.TimeReportResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.timelog.repositories.TimeReportRepository;
import team.sprintory_backend.user.models.User;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class TimeReportService {
    private final ProjectAccess access;
    private final TaskRepository tasks;
    private final TimeReportRepository reports;

    public TimeReportResponse allForTask(User actor, Long taskId, int page, int size) {
        Long projectId = tasks.findProjectIdById(taskId).orElseThrow(TimeReportService::missingTask);
        ProjectAccessResult checked;
        try { checked = member(projectId, actor); }
        catch (ResourceNotFoundException e) { throw missingTask(); }
        if (!checked.can(ProjectPermission.TIME_VIEW_ALL)) throw denied();
        validatePage(page, size);
        return reports.read(projectId, taskId, new TimeReportFilter(null, null, null, null, null, null, null, page, size), true);
    }

    public TimeReportResponse forProject(User actor, Long projectId, TimeReportFilter filter) {
        return forProject(actor, projectId, filter, false, false);
    }

    /** Export uses exactly the screen predicate, but reads all CSV entries or the first 1,000 PDF entries. */
    public TimeReportResponse forExport(User actor, Long projectId, TimeReportFilter filter, boolean pdf) {
        return forProject(actor, projectId, filter, true, pdf);
    }

    private TimeReportResponse forProject(User actor, Long projectId, TimeReportFilter filter,
                                          boolean export, boolean pdf) {
        var checked = member(projectId, actor);
        boolean all = checked.can(ProjectPermission.TIME_VIEW_ALL);
        Long userId = filter.userId();
        if (!all) {
            if (!export && userId != null && !userId.equals(actor.getId())) throw denied();
            userId = actor.getId();
        }
        validatePage(filter.page(), filter.size());
        if (filter.sprintId() != null && checked.project().getTemplate() == ProjectTemplate.KANBAN)
            throw new BadRequestException("Sprint filtering is only available for Scrum projects.");
        LocalDate to = filter.to() == null ? LocalDate.now() : filter.to();
        // Default to 14 calendar dates inclusive; avoid underflow for extreme input dates.
        if (filter.from() == null && to.isBefore(LocalDate.of(1, 1, 14)))
            throw new BadRequestException("Invalid date range.");
        LocalDate from = filter.from() == null ? to.minusDays(13) : filter.from();
        if (from.isAfter(to) || from.getYear() < 1 || to.getYear() > 9999)
            throw new BadRequestException("Invalid date range.");
        if (filter.q() != null && filter.q().length() > 255)
            throw new BadRequestException("Task search must be at most 255 characters.");
        TimeReportFilter effective = new TimeReportFilter(userId, filter.taskId(), filter.sprintId(),
                filter.milestoneId(), filter.q(), from, to, filter.page(), filter.size());
        return export ? reports.readExport(projectId, effective, all, pdf)
                : reports.read(projectId, null, effective, all);
    }

    private ProjectAccessResult member(Long projectId, User actor) {
        var checked = access.requireVisible(projectId, actor);
        if (checked.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        if (!checked.can(ProjectPermission.VIEW_WORK)) throw new AccessDeniedException("Project permission required: VIEW_WORK");
        return checked;
    }

    private static void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 50) throw new BadRequestException("Page must be non-negative and size must be between 1 and 50.");
    }
    private static AccessDeniedException denied() { return new AccessDeniedException("Project permission required: TIME_VIEW_ALL"); }
    private static ResourceNotFoundException missingTask() { return new ResourceNotFoundException("Task not found."); }
}
