package team.sprintory_backend.project.controllers;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.project.dto.AddProjectMembersRequest;
import team.sprintory_backend.project.dto.AddTeamToProjectRequest;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.dto.ProjectMemberResponse;
import team.sprintory_backend.project.dto.ProjectResponse;
import team.sprintory_backend.project.dto.ProjectBoardResponse;
import team.sprintory_backend.project.services.ProjectBoardService;
import team.sprintory_backend.project.dto.SetProjectRolesRequest;
import team.sprintory_backend.project.dto.UpdateProjectRequest;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

/**
 * R02 project endpoints. Creating and listing live under the workspace a project belongs to;
 * everything else is addressed by project id. Access rules live in the service, not here.
 */
@Tag(name = "Projects")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;
    private final ProjectBoardService projectBoardService;

    @Operation(summary = "Create a project with its board (any workspace member)")
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping("/workspaces/{workspaceId}/projects")
    public ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal AppUserDetails principal,
                                                  @PathVariable Long workspaceId,
                                                  @Valid @RequestBody CreateProjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectService.create(principal.getUser(), workspaceId, request));
    }

    /** {@code ?q=} searches the project name; {@code ?page=&size=} pages (max 100). */
    @Operation(summary = "List or search projects (workspace admins see all, members only their own)")
    @GetMapping("/workspaces/{workspaceId}/projects")
    public PageResponse<ProjectResponse> list(@AuthenticationPrincipal AppUserDetails principal,
                                              @PathVariable Long workspaceId,
                                              @RequestParam(required = false) String q,
                                              @RequestParam(defaultValue = "false") boolean showArchived,
                                              @RequestParam(required = false) team.sprintory_backend.project.models.ProjectLifecycleState status,
                                              Pageable pageable) {
        if (status != null) return projectService.list(principal.getUser(), workspaceId, q, pageable, showArchived, status);
        return showArchived ? projectService.list(principal.getUser(), workspaceId, q, pageable, true)
                : projectService.list(principal.getUser(), workspaceId, q, pageable);
    }

    @Operation(summary = "Get a project")
    @GetMapping("/projects/{projectId}")
    public ProjectResponse get(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId) {
        return projectService.get(principal.getUser(), projectId);
    }

    /** Name and description; a field left out is unchanged. */
    @Operation(summary = "Change a project's name and description (Project Manager / workspace admin)")
    @PatchMapping("/projects/{projectId}")
    public ProjectResponse update(@AuthenticationPrincipal AppUserDetails principal,
                                  @PathVariable Long projectId,
                                  @Valid @RequestBody UpdateProjectRequest request) {
        return projectService.update(principal.getUser(), projectId, request);
    }

    /** Board metadata and workflow columns; only project members with VIEW_WORK may read it. */
    @Operation(summary = "Get the board with its columns and task counts")
    @GetMapping("/projects/{projectId}/board")
    public ProjectBoardResponse board(@AuthenticationPrincipal AppUserDetails principal,
                                      @PathVariable Long projectId) {
        return projectBoardService.get(principal.getUser(), projectId);
    }

    /** {@code ?q=} searches first name, last name and email; {@code ?page=&size=} pages (max 100). */
    @Operation(summary = "List or search the members of a project")
    @GetMapping("/projects/{projectId}/members")
    public PageResponse<ProjectMemberResponse> listMembers(@AuthenticationPrincipal AppUserDetails principal,
                                                           @PathVariable Long projectId,
                                                           @RequestParam(required = false) String q,
                                                           Pageable pageable) {
        return projectService.listMembers(principal.getUser(), projectId, q, pageable);
    }

    @Operation(summary = "Add people to a project (Project Manager / workspace admin)")
    @PostMapping("/projects/{projectId}/members")
    public ResponseEntity<Void> addMembers(@AuthenticationPrincipal AppUserDetails principal,
                                           @PathVariable Long projectId,
                                           @Valid @RequestBody AddProjectMembersRequest request) {
        projectService.addMembers(principal.getUser(), projectId, request);
        return ResponseEntity.noContent().build();
    }

    /** Copies the team's current members into the project; it does not link the team. */
    @Operation(summary = "Add a whole team to a project (Project Manager / workspace admin)")
    @PostMapping("/projects/{projectId}/teams")
    public ResponseEntity<Void> addTeam(@AuthenticationPrincipal AppUserDetails principal,
                                        @PathVariable Long projectId,
                                        @Valid @RequestBody AddTeamToProjectRequest request) {
        projectService.addTeam(principal.getUser(), projectId, request);
        return ResponseEntity.noContent().build();
    }

    /** R03: replaces the member's role set; authorization and last-manager checks live in the service. */
    @Operation(summary = "Set a member's project roles (Project Manager / workspace admin)")
    @PutMapping("/projects/{projectId}/members/{userId}/roles")
    public ProjectMemberResponse setRoles(@AuthenticationPrincipal AppUserDetails principal,
                                          @PathVariable Long projectId,
                                          @PathVariable Long userId,
                                          @Valid @RequestBody SetProjectRolesRequest request) {
        return projectService.setRoles(principal.getUser(), projectId, userId, request.roles());
    }

    @Operation(summary = "Remove a person from a project (Project Manager / workspace admin)")
    @DeleteMapping("/projects/{projectId}/members/{userId}")
    public ResponseEntity<Void> removeMember(@AuthenticationPrincipal AppUserDetails principal,
                                             @PathVariable Long projectId,
                                             @PathVariable Long userId) {
        projectService.removeMember(principal.getUser(), projectId, userId);
        return ResponseEntity.noContent().build();
    }
}