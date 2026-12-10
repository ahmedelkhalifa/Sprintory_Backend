package team.sprintory_backend.report.export;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.security.access.AccessDeniedException;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.services.WorkloadService;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.audit.models.*;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ReportExportAudit {
    private final ProjectAccess access;
    private final AuditLogService audit;

    /** Synchronous; a failed audit prevents the response. No write permission needed for a read export. */
    @EventListener
    @Transactional(timeout = 2)
    public void exported(ReportExported event) {
        var checked = access.require(event.projectId(), event.actor(), ProjectPermission.VIEW_WORK);
        if (checked.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        // A membership or role can change while a large export is being rendered.
        if (event.report().equals("time") && !checked.can(ProjectPermission.TIME_VIEW_ALL)
                && !String.valueOf(event.actor().getId()).equals(event.filters().get("User ID"))) {
            throw new AccessDeniedException("Project permission required: TIME_VIEW_ALL");
        }
        if (event.report().equals("workload-history")) {
            AllocationScope scope = WorkloadService.scope(checked);
            if (scope == null || (scope == AllocationScope.OWN && "ALL".equals(event.filters().get("Scope"))))
                throw new AccessDeniedException("Project permission required: ALLOCATION_VIEW_OWN");
        }
        var project = checked.project();
        List<AuditChange> changes = new ArrayList<>();
        changes.add(AuditChange.of("report", null, event.report()));
        changes.add(AuditChange.of("format", null, event.format().name()));
        event.filters().forEach((key, value) -> changes.add(AuditChange.of(key, null, value)));
        audit.record(project.getWorkspace(), event.actor(), AuditAction.REPORT_EXPORTED, AuditTarget.project(project), project, changes.toArray(AuditChange[]::new));
    }
}
