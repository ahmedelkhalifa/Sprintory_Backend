package team.sprintory_backend.sprint.controllers;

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

@RestController @RequestMapping("/api/v1") @RequiredArgsConstructor
public class SprintController {
    private final SprintService sprints;

    @GetMapping("/projects/{projectId}/sprint-length")
    public SprintLengthResponse getSprintLength(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId) {
        return new SprintLengthResponse(sprints.projectSprintLength(principal.getUser(), projectId));
    }

    @PutMapping("/projects/{projectId}/sprint-length")
    public SprintLengthResponse sprintLength(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody SprintLengthRequest body) {
        return new SprintLengthResponse(sprints.setProjectSprintLength(
                principal.getUser(), projectId, body));
    }

    @GetMapping("/projects/{projectId}/sprints")
    public List<SprintResponse> list(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return sprints.list(principal.getUser(), projectId);
    }

    @GetMapping("/projects/{projectId}/sprints/history")
    public PageResponse<SprintResponse> history(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, Pageable pageable) {
        return sprints.history(principal.getUser(), projectId, Pageables.withoutSort(pageable));
    }

    @PostMapping("/projects/{projectId}/sprints")
    public ResponseEntity<SprintResponse> create(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody SprintRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sprints.create(principal.getUser(), projectId, body));
    }

    @GetMapping("/sprints/{sprintId}")
    public SprintResponse get(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId) {
        return sprints.get(principal.getUser(), sprintId);
    }

    @PatchMapping("/sprints/{sprintId}")
    public SprintResponse update(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId,
            @Valid @RequestBody SprintRequest body) {
        return sprints.update(principal.getUser(), sprintId, body);
    }

    @DeleteMapping("/sprints/{sprintId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId) {
        sprints.delete(principal.getUser(), sprintId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sprints/{sprintId}/start")
    public SprintResponse start(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId,
            @RequestBody(required = false) @Valid StartSprintRequest body) {
        return sprints.start(principal.getUser(), sprintId, body);
    }

    @GetMapping("/sprints/{sprintId}/close-preview")
    public CloseSprintPreviewResponse closePreview(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId) {
        return sprints.closePreview(principal.getUser(), sprintId);
    }

    @PostMapping("/sprints/{sprintId}/complete")
    public CompleteSprintResponse complete(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId, @Valid @RequestBody CompleteSprintRequest body) {
        return sprints.complete(principal.getUser(), sprintId, body);
    }

    @PostMapping("/sprints/{sprintId}/cancel")
    public CompleteSprintResponse cancel(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId, @Valid @RequestBody CancelSprintRequest body) {
        return sprints.cancel(principal.getUser(), sprintId, body);
    }

    @PostMapping("/projects/{projectId}/sprints/move")
    public ResponseEntity<Void> move(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody MoveSprintTaskRequest body) {
        sprints.move(principal.getUser(), projectId, body);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sprints/{sprintId}/capacity-suggestion")
    public CapacitySuggestionResponse capacity(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId) {
        return sprints.suggestion(principal.getUser(), sprintId);
    }

    @PutMapping("/sprints/{sprintId}/availability/{userId}")
    public CapacitySuggestionResponse availability(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId, @PathVariable Long userId, @Valid @RequestBody AvailabilityRequest body) {
        return sprints.setAvailability(principal.getUser(), sprintId, userId, body);
    }

    @GetMapping("/sprints/{sprintId}/commitment")
    public List<SprintCommitmentResponse> commitment(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId) {
        return sprints.committedItems(principal.getUser(), sprintId);
    }

    @GetMapping("/sprints/{sprintId}/burndown")
    public BurndownResponse burndown(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId,
            @RequestParam(required = false) String unit, @RequestParam(required = false) String days) {
        return sprints.burndown(principal.getUser(), sprintId, BurndownUnit.fromQuery(unit), BurndownDays.fromQuery(days));
    }

    @GetMapping("/projects/{projectId}/velocity")
    public VelocityResponse velocity(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
            @RequestParam(defaultValue = "6") int limit) {
        return sprints.velocity(principal.getUser(), projectId, limit);
    }

    @GetMapping("/sprints/{sprintId}/scope-history")
    public PageResponse<SprintScopeChangeResponse> scopeHistory(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long sprintId, Pageable pageable) {
        return sprints.scopeHistory(principal.getUser(), sprintId, Pageables.withoutSort(pageable));
    }
}
