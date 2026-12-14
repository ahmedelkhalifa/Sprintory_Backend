package team.sprintory_backend.sprint.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import team.sprintory_backend.sprint.dto.*;
import team.sprintory_backend.sprint.models.BurndownDays;
import team.sprintory_backend.sprint.models.BurndownUnit;
import team.sprintory_backend.sprint.services.SprintService;
import java.util.List;

@Tag(name = "Sprints")
@RestController @RequestMapping("/api/v1") @RequiredArgsConstructor
public class SprintController {
    private final SprintService sprints;

    @Operation(summary = "Get the default sprint length of a project")
    @GetMapping("/projects/{projectId}/sprint-length")
    public SprintLengthResponse getSprintLength(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId) {
        return new SprintLengthResponse(sprints.projectSprintLength(principal.getUser(), projectId));
    }

    @Operation(summary = "Change the default sprint length of a project (Project Manager / workspace admin)")
    @PutMapping("/projects/{projectId}/sprint-length")
    public SprintLengthResponse sprintLength(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody SprintLengthRequest body) {
        return new SprintLengthResponse(sprints.setProjectSprintLength(
                principal.getUser(), projectId, body));
    }

    @Operation(summary = "List the sprints of a project")
    @GetMapping("/projects/{projectId}/sprints")
    public List<SprintResponse> list(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return sprints.list(principal.getUser(), projectId);
    }

    @Operation(summary = "List past sprints, newest first")
    @GetMapping("/projects/{projectId}/sprints/history")
    public PageResponse<SprintResponse> history(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, Pageable pageable) {
        return sprints.history(principal.getUser(), projectId, Pageables.withoutSort(pageable));
    }

    @Operation(summary = "Create a sprint (Scrum Master)")
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping("/projects/{projectId}/sprints")
    public ResponseEntity<SprintResponse> create(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody SprintRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sprints.create(principal.getUser(), projectId, body));
    }

    @Operation(summary = "Get a sprint")
    @GetMapping("/sprints/{sprintId}")
    public SprintResponse get(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId) {
        return sprints.get(principal.getUser(), sprintId);
    }

    @Operation(summary = "Change a sprint (Scrum Master)")
    @PatchMapping("/sprints/{sprintId}")
    public SprintResponse update(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId,
            @Valid @RequestBody SprintRequest body) {
        return sprints.update(principal.getUser(), sprintId, body);
    }

    @Operation(summary = "Delete a planned sprint (Scrum Master)")
    @DeleteMapping("/sprints/{sprintId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId) {
        sprints.delete(principal.getUser(), sprintId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Start a sprint (Scrum Master)")
    @PostMapping("/sprints/{sprintId}/start")
    public SprintResponse start(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId,
            @RequestBody(required = false) @Valid StartSprintRequest body) {
        return sprints.start(principal.getUser(), sprintId, body);
    }

    @Operation(summary = "Preview what closing a sprint would do")
    @GetMapping("/sprints/{sprintId}/close-preview")
    public CloseSprintPreviewResponse closePreview(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId) {
        return sprints.closePreview(principal.getUser(), sprintId);
    }

    @Operation(summary = "Close the active sprint (Scrum Master)")
    @PostMapping("/sprints/{sprintId}/complete")
    public CompleteSprintResponse complete(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId, @Valid @RequestBody CompleteSprintRequest body) {
        return sprints.complete(principal.getUser(), sprintId, body);
    }

    @Operation(summary = "Cancel the active sprint (Product Owner / Project Manager)")
    @PostMapping("/sprints/{sprintId}/cancel")
    public CompleteSprintResponse cancel(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId, @Valid @RequestBody CancelSprintRequest body) {
        return sprints.cancel(principal.getUser(), sprintId, body);
    }

    @Operation(summary = "Move a task into, within or out of a sprint (Scrum Master)")
    @PostMapping("/projects/{projectId}/sprints/move")
    public ResponseEntity<Void> move(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody MoveSprintTaskRequest body) {
        sprints.move(principal.getUser(), projectId, body);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get the suggested capacity of a sprint")
    @GetMapping("/sprints/{sprintId}/capacity-suggestion")
    public CapacitySuggestionResponse capacity(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId) {
        return sprints.suggestion(principal.getUser(), sprintId);
    }

    @Operation(summary = "Set a person's available days in a sprint (Scrum Master)")
    @PutMapping("/sprints/{sprintId}/availability/{userId}")
    public CapacitySuggestionResponse availability(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId, @PathVariable Long userId, @Valid @RequestBody AvailabilityRequest body) {
        return sprints.setAvailability(principal.getUser(), sprintId, userId, body);
    }

    @Operation(summary = "List the tasks committed at the start of a sprint")
    @GetMapping("/sprints/{sprintId}/commitment")
    public List<SprintCommitmentResponse> commitment(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId) {
        return sprints.committedItems(principal.getUser(), sprintId);
    }

    @Operation(summary = "Get the burndown of a sprint")
    @GetMapping("/sprints/{sprintId}/burndown")
    public BurndownResponse burndown(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId,
            @RequestParam(required = false) String unit, @RequestParam(required = false) String days) {
        return sprints.burndown(principal.getUser(), sprintId, BurndownUnit.fromQuery(unit), BurndownDays.fromQuery(days));
    }

    @Operation(summary = "Get the velocity of the last completed sprints")
    @GetMapping("/projects/{projectId}/velocity")
    public VelocityResponse velocity(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
            @RequestParam(defaultValue = "6") int limit) {
        return sprints.velocity(principal.getUser(), projectId, limit);
    }

    @Operation(summary = "List the scope changes of a sprint")
    @GetMapping("/sprints/{sprintId}/scope-history")
    public PageResponse<SprintScopeChangeResponse> scopeHistory(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId, Pageable pageable) {
        return sprints.scopeHistory(principal.getUser(), sprintId, Pageables.withoutSort(pageable));
    }
}
