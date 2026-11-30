package team.sprintory_backend.timelog.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import team.sprintory_backend.timelog.dto.TimeEntryRequest;
import team.sprintory_backend.timelog.dto.TimeEntryResponse;
import team.sprintory_backend.timelog.dto.TimeSummaryResponse;
import team.sprintory_backend.timelog.services.TimeEntryService;
import team.sprintory_backend.timelog.dto.TimeReportFilter;
import team.sprintory_backend.timelog.dto.TimeReportResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.timelog.services.TimeReportService;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TimeEntryController {
    private final TimeEntryService time;
    private final TimeReportService reports;

    @PostMapping("/tasks/{taskId}/time-entries")
    public ResponseEntity<TimeEntryResponse> create(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long taskId, @RequestBody TimeEntryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(time.create(principal.getUser(), taskId, request));
    }

    @PutMapping("/time-entries/{entryId}")
    public TimeEntryResponse update(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long entryId, @RequestBody TimeEntryRequest request) {
        return time.update(principal.getUser(), entryId, request);
    }

    @DeleteMapping("/time-entries/{entryId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long entryId) {
        time.delete(principal.getUser(), entryId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/tasks/{taskId}/time-entries", params = "scope!=all")
    public List<TimeEntryResponse> mine(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long taskId, @RequestParam(defaultValue = "true") boolean mine,
            @RequestParam(defaultValue = "mine") String scope) {
        if (!"mine".equals(scope)) throw new BadRequestException("Scope must be mine or all.");
        return time.mine(principal.getUser(), taskId, mine);
    }

    @GetMapping(value = "/tasks/{taskId}/time-entries", params = "scope=all")
    public TimeReportResponse all(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long taskId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return reports.allForTask(principal.getUser(), taskId, page, size);
    }

    @GetMapping("/projects/{projectId}/time-entries")
    public TimeReportResponse project(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
            @RequestParam(required = false) Long userId, @RequestParam(required = false) Long taskId,
            @RequestParam(required = false) Long sprintId, @RequestParam(required = false) Long milestoneId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return reports.forProject(principal.getUser(), projectId,
                new TimeReportFilter(userId, taskId, sprintId, milestoneId, q, from, to, page, size));
    }

    @GetMapping("/tasks/{taskId}/time-summary")
    public TimeSummaryResponse summary(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long taskId) {
        return time.summary(principal.getUser(), taskId);
    }
}
