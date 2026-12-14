package team.sprintory_backend.report.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.report.dto.ProgressReportResponse;
import team.sprintory_backend.report.dto.SprintReportResponse;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse;
import team.sprintory_backend.report.services.ProgressReportService;
import team.sprintory_backend.report.services.SprintReportService;
import team.sprintory_backend.report.services.WorkloadHistoryService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.time.LocalDate;

/** The Reports tab's new reports (PMP-55, docs/reports-docs.md). */
@Tag(name = "Reports")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ReportController {
    private final ProgressReportService progress;
    private final SprintReportService sprintReports;
    private final WorkloadHistoryService workloadHistory;

    @Operation(summary = "Get the progress report of a project")
    @GetMapping("/projects/{projectId}/reports/progress")
    public ProgressReportResponse progress(@AuthenticationPrincipal AppUserDetails principal,
                                           @PathVariable Long projectId,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                           @RequestParam(required = false) Long sprintId,
                                           @RequestParam(required = false) Long milestoneId) {
        return progress.progress(principal.getUser(), projectId, from, to, sprintId, milestoneId);
    }

    @Operation(summary = "Get the report of a sprint")
    @GetMapping("/sprints/{sprintId}/report")
    public SprintReportResponse sprint(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId) {
        return sprintReports.report(principal.getUser(), sprintId);
    }

    @Operation(summary = "Get the workload history (Members see only themselves, Viewers have no access)")
    @GetMapping("/projects/{projectId}/reports/workload-history")
    public WorkloadHistoryResponse workloadHistory(@AuthenticationPrincipal AppUserDetails principal,
                                                   @PathVariable Long projectId,
                                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return workloadHistory.history(principal.getUser(), projectId, from, to);
    }
}
