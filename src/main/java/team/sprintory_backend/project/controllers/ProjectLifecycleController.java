package team.sprintory_backend.project.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.project.dto.*;
import team.sprintory_backend.project.services.ProjectLifecycleService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.util.List;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@RequiredArgsConstructor
public class ProjectLifecycleController {
    private final ProjectLifecycleService lifecycle;

    @PostMapping("/complete")
    public ProjectResponse complete(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
                                    @Valid @RequestBody CompleteProjectRequest request) {
        return lifecycle.complete(principal.getUser(), projectId, request);
    }
    @PostMapping("/archive")
    public ProjectResponse archive(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
                                   @Valid @RequestBody(required = false) ArchiveProjectRequest request) {
        return lifecycle.archive(principal.getUser(), projectId, request);
    }
    @PostMapping("/restore")
    public ProjectResponse restore(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return lifecycle.restore(principal.getUser(), projectId);
    }
    @PostMapping("/reopen")
    public ProjectResponse reopen(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return lifecycle.reopen(principal.getUser(), projectId);
    }
    @GetMapping("/closure-summary")
    public ProjectClosureSummary.Saved latest(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return lifecycle.summary(principal.getUser(), projectId, null);
    }
    @GetMapping("/closure-summaries")
    public List<Long> history(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return lifecycle.history(principal.getUser(), projectId);
    }
    @GetMapping("/closure-summaries/{summaryId}")
    public ProjectClosureSummary.Saved summary(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
                                                @PathVariable Long summaryId) {
        return lifecycle.summary(principal.getUser(), projectId, summaryId);
    }
}
