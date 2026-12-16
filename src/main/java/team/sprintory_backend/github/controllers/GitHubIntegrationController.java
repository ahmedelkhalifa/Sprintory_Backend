package team.sprintory_backend.github.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.github.dto.AutoMoveRequest;
import team.sprintory_backend.github.dto.ConnectRepositoryRequest;
import team.sprintory_backend.github.dto.GitHubAuthorizeRequest;
import team.sprintory_backend.github.dto.GitHubAuthorizeResponse;
import team.sprintory_backend.github.dto.GitHubLinkResponse;
import team.sprintory_backend.github.dto.GitHubSettingsResponse;
import team.sprintory_backend.github.dto.RepositoryConnectionResponse;
import team.sprintory_backend.github.services.GitHubIntegrationService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

/** GitHub integration (R28), contract docs/integrations-docs.md §3. Rules live in {@link GitHubIntegrationService}. */
@Tag(name = "GitHub integration")
@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@RequiredArgsConstructor
public class GitHubIntegrationController {

    private final GitHubIntegrationService github;

    /** §3.1. */
    @Operation(summary = "Get the GitHub settings and connected repositories of a project")
    @GetMapping("/integrations/github")
    public GitHubSettingsResponse settings(@AuthenticationPrincipal AppUserDetails principal,
                                           @PathVariable Long projectId) {
        return github.settings(principal.getUser(), projectId);
    }

    /** §3.2. */
    @Operation(summary = "Finish the GitHub authorization and list the repositories I can connect (Project Manager / workspace admin)")
    @PostMapping("/integrations/github/authorize")
    public GitHubAuthorizeResponse authorize(@AuthenticationPrincipal AppUserDetails principal,
                                             @PathVariable Long projectId,
                                             @Valid @RequestBody GitHubAuthorizeRequest request) {
        return github.authorize(principal.getUser(), projectId, request.code());
    }

    /** §3.3. */
    @Operation(summary = "Connect a repository (Project Manager / workspace admin)")
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping("/integrations/github/repositories")
    public ResponseEntity<RepositoryConnectionResponse> connect(@AuthenticationPrincipal AppUserDetails principal,
                                                                @PathVariable Long projectId,
                                                                @Valid @RequestBody ConnectRepositoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(github.connect(principal.getUser(), projectId, request));
    }

    /** §3.4. */
    @Operation(summary = "Disconnect a repository (Project Manager / workspace admin)")
    @DeleteMapping("/integrations/github/repositories/{connectionId}")
    public ResponseEntity<Void> disconnect(@AuthenticationPrincipal AppUserDetails principal,
                                           @PathVariable Long projectId, @PathVariable Long connectionId) {
        github.disconnect(principal.getUser(), projectId, connectionId);
        return ResponseEntity.noContent().build();
    }

    /** §3.5. */
    @Operation(summary = "Switch auto-move on merge and branch commit links (Project Manager / workspace admin)")
    @PatchMapping("/integrations/github")
    public GitHubSettingsResponse setAutoMove(@AuthenticationPrincipal AppUserDetails principal,
                                              @PathVariable Long projectId,
                                              @Valid @RequestBody AutoMoveRequest request) {
        return github.setAutoMove(principal.getUser(), projectId, request);
    }

    /** §3.6: newest first; {@code ?sort=} is ignored. */
    @Operation(summary = "List the branches, pull requests and commits of a task, newest first")
    @GetMapping("/tasks/{taskId}/github-links")
    public PageResponse<GitHubLinkResponse> links(@AuthenticationPrincipal AppUserDetails principal,
                                                  @PathVariable Long projectId, @PathVariable Long taskId,
                                                  Pageable pageable) {
        return github.links(principal.getUser(), projectId, taskId, pageable);
    }
}
