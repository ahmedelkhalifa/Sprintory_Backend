package team.sprintory_backend.project.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.project.dto.*;
import team.sprintory_backend.project.services.ProjectLifecycleService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.util.List;

@Tag(name = "Project lifecycle")
@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@RequiredArgsConstructor
public class ProjectLifecycleController {
    private final ProjectLifecycleService lifecycle;

    @Operation(summary = "Complete a project (Project Manager / workspace admin)")
    @PostMapping("/complete")
    public ProjectResponse complete(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
                                    @Valid @RequestBody CompleteProjectRequest request) {
        return lifecycle.complete(principal.getUser(), projectId, request);
    }
    @Operation(summary = "Archive a project (Project Manager / workspace admin)")
    @PostMapping("/archive")
    public ProjectResponse archive(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
                                   @Valid @RequestBody(required = false) ArchiveProjectRequest request) {
        return lifecycle.archive(principal.getUser(), projectId, request);
    }
    @Operation(summary = "Restore an archived project (Project Manager / workspace admin)")
    @PostMapping("/restore")
    public ProjectResponse restore(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return lifecycle.restore(principal.getUser(), projectId);
    }
    @Operation(summary = "Reopen a completed project (Project Manager / workspace admin)")
    @PostMapping("/reopen")
    public ProjectResponse reopen(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return lifecycle.reopen(principal.getUser(), projectId);
    }
    @Operation(summary = "Get the latest closure summary")
    @GetMapping("/closure-summary")
    public ProjectClosureSummary.Saved latest(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return lifecycle.summary(principal.getUser(), projectId, null);
    }
    @Operation(summary = "List the ids of all closure summaries")
    @GetMapping("/closure-summaries")
    public List<Long> history(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return lifecycle.history(principal.getUser(), projectId);
    }
    @Operation(summary = "Get one closure summary")
    @GetMapping("/closure-summaries/{summaryId}")
    public ProjectClosureSummary.Saved summary(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
                                                @PathVariable Long summaryId) {
        return lifecycle.summary(principal.getUser(), projectId, summaryId);
    }
}
