package team.sprintory_backend.health.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.health.dto.ProjectHealthResponse;
import team.sprintory_backend.health.services.ProjectHealthService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.util.List;

/** The project health card and the workspace project cards' labels (PMP-57, docs/project-health-docs.md). */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ProjectHealthController {
    private final ProjectHealthService health;

    @GetMapping("/projects/{projectId}/health")
    public ProjectHealthResponse health(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return health.health(principal.getUser(), projectId);
    }

    /** {@code ids} is optional here so a missing list gets the service's 400 message. */
    @GetMapping("/workspaces/{workspaceId}/projects/health")
    public List<ProjectHealthResponse> batch(@AuthenticationPrincipal AppUserDetails principal,
                                             @PathVariable Long workspaceId,
                                             @RequestParam(required = false) List<Long> ids) {
        return health.batch(principal.getUser(), workspaceId, ids);
    }
}
