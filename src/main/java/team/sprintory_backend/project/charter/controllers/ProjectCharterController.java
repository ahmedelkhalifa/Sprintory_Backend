package team.sprintory_backend.project.charter.controllers;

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
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.project.charter.dto.*;
import team.sprintory_backend.project.charter.services.ProjectCharterService;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import java.util.List;

/** REST contract for PMP-116. All paths are within the authenticated /api/v1 router. */
@Tag(name = "Project charter")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/charter")
@RequiredArgsConstructor
public class ProjectCharterController {
    private final ProjectCharterService charters;

    @Operation(summary = "Get the charter: goals, scope and stakeholders")
    @GetMapping
    public CharterResponse get(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return charters.get(principal.getUser(), projectId);
    }

    @Operation(summary = "List the changes of the charter, newest first")
    @GetMapping("/history")
    public PageResponse<CharterHistoryResponse> history(@AuthenticationPrincipal AppUserDetails principal,
                                                         @PathVariable Long projectId, Pageable pageable) {
        return charters.history(principal.getUser(), projectId, pageable);
    }

    @Operation(summary = "Add a goal (Project Manager / Product Owner)")
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping("/goals")
    public ResponseEntity<CharterGoalResponse> createGoal(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody CharterGoalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(charters.addGoal(principal.getUser(), projectId, request));
    }

    @Operation(summary = "Change a goal (Project Manager / Product Owner)")
    @PutMapping("/goals/{goalId}")
    public CharterGoalResponse updateGoal(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @PathVariable Long goalId,
            @Valid @RequestBody CharterGoalRequest request) {
        return charters.updateGoal(principal.getUser(), projectId, goalId, request);
    }

    @Operation(summary = "Delete a goal (Project Manager / Product Owner)")
    @DeleteMapping("/goals/{goalId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGoal(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @PathVariable Long goalId) {
        charters.removeGoal(principal.getUser(), projectId, goalId);
    }

    @Operation(summary = "Reorder the goals (Project Manager / Product Owner)")
    @PutMapping("/goals/order")
    public List<CharterGoalResponse> reorder(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody CharterGoalOrderRequest request) {
        return charters.reorderGoals(principal.getUser(), projectId, request);
    }

    @Operation(summary = "Replace the scope (Project Manager / Product Owner)")
    @PutMapping("/scope")
    public CharterResponse scope(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
                                 @RequestBody CharterScopeRequest request) {
        return charters.replaceScope(principal.getUser(), projectId, request);
    }

    @Operation(summary = "Add a stakeholder (Project Manager / Product Owner)")
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping("/stakeholders")
    public ResponseEntity<CharterStakeholderResponse> createStakeholder(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @Valid @RequestBody CharterStakeholderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(charters.addStakeholder(principal.getUser(), projectId, request));
    }

    @Operation(summary = "Change a stakeholder (Project Manager / Product Owner)")
    @PutMapping("/stakeholders/{stakeholderId}")
    public CharterStakeholderResponse updateStakeholder(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @PathVariable Long stakeholderId,
            @Valid @RequestBody CharterStakeholderRequest request) {
        return charters.updateStakeholder(principal.getUser(), projectId, stakeholderId, request);
    }

    @Operation(summary = "Delete a stakeholder (Project Manager / Product Owner)")
    @DeleteMapping("/stakeholders/{stakeholderId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStakeholder(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @PathVariable Long stakeholderId) {
        charters.removeStakeholder(principal.getUser(), projectId, stakeholderId);
    }
}
