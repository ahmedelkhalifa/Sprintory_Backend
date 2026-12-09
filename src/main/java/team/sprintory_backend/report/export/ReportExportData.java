package team.sprintory_backend.report.export;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.report.services.*;
import team.sprintory_backend.sprint.models.*;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.timelog.dto.TimeReportFilter;
import team.sprintory_backend.timelog.services.TimeReportService;
import team.sprintory_backend.user.models.User;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static team.sprintory_backend.report.export.ExportDocument.filters;

/** One authorized, repeatable-read snapshot. Rendering runs after the transaction closes. */
@Service
@RequiredArgsConstructor
public class ReportExportData {
    private static final String PERSONAL = "Contains personal data. Share only with authorised people.";
    private final ProjectAccess access;
    private final SprintRepository sprintRepository;
    private final SprintService sprints;
    private final ProgressReportService progress;
    private final SprintReportService sprintReports;
    private final WorkloadHistoryService workload;
    private final TimeReportService time;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ, timeout = 14)
    public ExportDocument project(User actor, Long projectId, String report, ExportFormat format, Map<String,String> params) {
        Project project = member(actor, projectId);
        ExportFilters f = new ExportFilters(params);
        List<String> notices = new ArrayList<>();
        List<ExportDocument.Table> tables;
        Map<String,String> effective;
        String title;
        switch (report) {
            case "progress" -> {
                f.allow("from", "to", "sprintId", "milestoneId");
                var r = progress.progress(actor, projectId, f.date("from"), f.date("to"), f.id("sprintId"), f.id("milestoneId"));
                effective = filters("From", r.from(), "To", r.to(), "Sprint ID", all(r.sprintId()), "Milestone ID", all(r.milestoneId()));
                notices.add("Unestimated tasks: " + r.summary().unestimatedTasks());
                tables = ReportTables.progress(r); title = "Progress";
            }
            case "burndown" -> {
                f.allow("sprintId", "unit", "days");
                Long sprintId = f.requiredId("sprintId");
                if (!sprintRepository.findProjectId(sprintId).filter(projectId::equals).isPresent()) throw missingSprint();
                var r = sprints.burndown(actor, sprintId, BurndownUnit.fromQuery(f.text("unit")), BurndownDays.fromQuery(f.text("days")));
                effective = filters("Sprint ID", sprintId, "Sprint", r.sprintName(), "Unit", r.unit(), "Days", r.days());
                if (r.sprintStatus() == SprintStatus.ACTIVE) notices.add("In progress, numbers may change");
                if (!r.hasDailyData()) notices.add("No daily data recorded.");
                if (r.summary().unestimatedTasks() != null) notices.add("Unestimated tasks: " + r.summary().unestimatedTasks());
                tables = ReportTables.burndown(r); title = "Burndown";
            }
            case "velocity" -> {
                f.allow("limit"); int limit = f.integer("limit", 6);
                var r = sprints.velocity(actor, projectId, limit);
                effective = filters("Limit", limit);
                if (r.sprints().isEmpty()) notices.add("No completed sprints with recorded points.");
                tables = ReportTables.velocity(r); title = "Velocity";
            }
            case "time" -> {
                f.allow("from", "to", "userId", "taskId", "sprintId", "milestoneId", "q", "groupBy", "page", "size");
                String groupBy = f.grouping();
                var filter = new TimeReportFilter(f.id("userId"), f.id("taskId"), f.id("sprintId"), f.id("milestoneId"), f.text("q"), f.date("from"), f.date("to"), 0, 50);
                var r = time.forExport(actor, projectId, filter, format == ExportFormat.PDF);
                effective = filters("From", r.from(), "To", r.to(), "User ID", all(r.canViewAll() ? filter.userId() : actor.getId()), "Task ID", all(filter.taskId()), "Sprint ID", all(filter.sprintId()), "Milestone ID", all(filter.milestoneId()), "Search", all(filter.q()), "Group by", groupBy);
                notices.add(PERSONAL);
                if (format == ExportFormat.PDF && r.entries().totalElements() > r.entries().content().size()) notices.add("List shortened to 1,000 rows. Export CSV for the full list.");
                if (r.entries().totalElements() == 0) notices.add("No time logged in this period.");
                tables = ReportTables.time(r, groupBy); title = "Time";
            }
            case "workload-history" -> {
                f.allow("from", "to");
                var r = workload.history(actor, projectId, f.date("from"), f.date("to"));
                effective = filters("From", r.from(), "To", r.to(), "Scope", r.scope());
                notices.add(PERSONAL); notices.add("Based on allocations as they are now");
                tables = ReportTables.workload(r); title = "Workload history";
            }
            default -> throw new BadRequestException("Unknown report.");
        }
        return document(actor, project, report, title, effective, notices, tables);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ, timeout = 14)
    public ExportDocument sprint(User actor, Long sprintId, Map<String,String> params) {
        new ExportFilters(params).allow();
        Long projectId = sprintRepository.findProjectId(sprintId).orElseThrow(ReportExportData::missingSprint);
        Project project = member(actor, projectId);
        var r = sprintReports.report(actor, sprintId);
        List<String> notices = new ArrayList<>();
        if (r.live()) notices.add("In progress, numbers may change");
        notices.add("Unestimated tasks: " + r.unestimatedTasks());
        return document(actor, project, "sprint-" + sprintId, "Sprint", filters("Sprint ID", sprintId, "Sprint", r.sprint().name()), notices, ReportTables.sprint(r));
    }

    private Project member(User actor, Long projectId) {
        var checked = access.requireVisible(projectId, actor);
        if (checked.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        if (!checked.can(ProjectPermission.VIEW_WORK)) throw new AccessDeniedException("Project permission required: VIEW_WORK");
        return checked.project();
    }
    private static ResourceNotFoundException missingSprint() { return new ResourceNotFoundException("Sprint not found."); }
    private static Object all(Object value) { return value == null ? "All" : value; }
    private static ExportDocument document(User actor, Project project, String report, String title, Map<String,String> effective, List<String> notices, List<ExportDocument.Table> tables) {
        // Bound the uncompressed input before any renderer builds large strings/images.
        long chars = 0;
        for (var table : tables) for (var row : table.rows()) {
            if (Thread.currentThread().isInterrupted()) throw ExportException.tooLarge();
            for (Object value : row) chars += value == null ? 1 : value.toString().length() + 1L;
            if (chars > 50L * 1024 * 1024) throw ExportException.tooLarge();
        }
        return new ExportDocument(project.getId(), project.getKey(), project.getName(), report, title, ZonedDateTime.now(), AuditTarget.displayName(actor), effective, notices, tables);
    }
}
