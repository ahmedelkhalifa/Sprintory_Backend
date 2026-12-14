package team.sprintory_backend.allocation.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.allocation.dto.AllocationListResponse;
import team.sprintory_backend.allocation.dto.AllocationLoadResponse;
import team.sprintory_backend.allocation.dto.AllocationRequest;
import team.sprintory_backend.allocation.dto.AllocationSaveResponse;
import team.sprintory_backend.allocation.dto.AllocationUpdateRequest;
import team.sprintory_backend.allocation.dto.TaskAllocationsResponse;
import team.sprintory_backend.allocation.dto.TeamCapacitySummaryResponse;
import team.sprintory_backend.allocation.services.AllocationService;
import team.sprintory_backend.allocation.services.WorkloadService;
import team.sprintory_backend.allocation.dto.WorkloadResponse;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.time.LocalDate;

/** Allocations (R20), contract docs/allocations-docs.md. Rules live in {@link AllocationService}. */
@Tag(name = "Allocations and workload")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AllocationController {

    private final AllocationService allocations;
    private final WorkloadService workload;

    /** PMP-53: read-only daily or weekly workload. */
    @Operation(summary = "Get the daily or weekly workload (Members see only themselves, Viewers have no access)")
    @GetMapping("/projects/{projectId}/workload")
    public WorkloadResponse workload(@AuthenticationPrincipal AppUserDetails principal,
                                     @PathVariable Long projectId,
                                     @RequestParam(required = false) String granularity,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return workload.workload(principal.getUser(), projectId, granularity, from, to);
    }

    /** §3.1. */
    @Operation(summary = "List allocations (Members see only their own, Viewers have no access)")
    @GetMapping("/projects/{projectId}/allocations")
    public AllocationListResponse list(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long projectId) {
        return allocations.list(principal.getUser(), projectId);
    }

    /** §3.2. */
    @Operation(summary = "Allocate a person to the project or a task (Project Manager / workspace admin)")
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping("/projects/{projectId}/allocations")
    public ResponseEntity<AllocationSaveResponse> create(@AuthenticationPrincipal AppUserDetails principal,
                                                         @PathVariable Long projectId,
                                                         @Valid @RequestBody AllocationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(allocations.create(principal.getUser(), projectId, request));
    }

    /** §3.5: the dialog's live check; required parameters are checked by the service for the documented 400s. */
    @Operation(summary = "Check a person's load before saving an allocation (Project Manager / workspace admin)")
    @GetMapping("/projects/{projectId}/allocations/load")
    public AllocationLoadResponse load(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long projectId,
                                       @RequestParam(required = false) Long userId,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                                       @RequestParam(required = false) Integer percent,
                                       @RequestParam(required = false) Long taskId,
                                       @RequestParam(required = false) Long excludeAllocationId) {
        return allocations.load(principal.getUser(), projectId, userId, startDate, endDate, percent, taskId,
                excludeAllocationId);
    }

    /** §3.3: replaces percent, dates and note. */
    @Operation(summary = "Change an allocation (Project Manager / workspace admin)")
    @PutMapping("/allocations/{allocationId}")
    public AllocationSaveResponse update(@AuthenticationPrincipal AppUserDetails principal,
                                         @PathVariable Long allocationId,
                                         @Valid @RequestBody AllocationUpdateRequest request) {
        return allocations.update(principal.getUser(), allocationId, request);
    }

    /** §3.4. */
    @Operation(summary = "Delete an allocation (Project Manager / workspace admin)")
    @DeleteMapping("/allocations/{allocationId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long allocationId) {
        allocations.delete(principal.getUser(), allocationId);
        return ResponseEntity.noContent().build();
    }

    /** §3.7: the Team capacity card on the project Overview. */
    @Operation(summary = "Get the team capacity card of the project overview")
    @GetMapping("/projects/{projectId}/team-capacity/summary")
    public TeamCapacitySummaryResponse summary(@AuthenticationPrincipal AppUserDetails principal,
                                               @PathVariable Long projectId) {
        return allocations.summary(principal.getUser(), projectId);
    }

    /** §3.6. */
    @Operation(summary = "List the allocations of a task")
    @GetMapping("/tasks/{taskId}/allocations")
    public TaskAllocationsResponse listForTask(@AuthenticationPrincipal AppUserDetails principal,
                                               @PathVariable Long taskId) {
        return allocations.listForTask(principal.getUser(), taskId);
    }
}
