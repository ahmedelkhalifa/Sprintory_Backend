# Projects — REST reference

10 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/workspaces/{workspaceId}/projects` | [Create a project with its board (any workspace member)](#operation-1) | 201 |
| GET | `/api/v1/workspaces/{workspaceId}/projects` | [List or search projects (workspace admins see all, members only their own)](#operation-2) | 200 |
| GET | `/api/v1/projects/{projectId}` | [Get a project](#operation-3) | 200 |
| PATCH | `/api/v1/projects/{projectId}` | [Change a project's name and description (Project Manager / workspace admin)](#operation-4) | 200 |
| GET | `/api/v1/projects/{projectId}/board` | [Get the board with its columns and task counts](#operation-5) | 200 |
| GET | `/api/v1/projects/{projectId}/members` | [List or search the members of a project](#operation-6) | 200 |
| POST | `/api/v1/projects/{projectId}/members` | [Add people to a project (Project Manager / workspace admin)](#operation-7) | 204 |
| POST | `/api/v1/projects/{projectId}/teams` | [Add a whole team to a project (Project Manager / workspace admin)](#operation-8) | 204 |
| PUT | `/api/v1/projects/{projectId}/members/{userId}/roles` | [Set a member's project roles (Project Manager / workspace admin)](#operation-9) | 200 |
| DELETE | `/api/v1/projects/{projectId}/members/{userId}` | [Remove a person from a project (Project Manager / workspace admin)](#operation-10) | 204 |

## Operation 1

**POST `/api/v1/workspaces/{workspaceId}/projects`** — Create a project with its board (any workspace member).

Handler: [ProjectController.create](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L48). Return declaration: `ResponseEntity<ProjectResponse>` — [ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `request` | `CreateProjectRequest` — [CreateProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/CreateProjectRequest.java#L10) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectService.create](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L90).

## Operation 2

**GET `/api/v1/workspaces/{workspaceId}/projects`** — List or search projects (workspace admins see all, members only their own).

Handler: [ProjectController.list](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L59). Return declaration: `PageResponse<ProjectResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `q` | `String` `@RequestParam(required = false)` |
| `showArchived` | `boolean` `@RequestParam(defaultValue = "false")` |
| `status` | `team.sprintory_backend.project.models.ProjectLifecycleState` — [ProjectLifecycleState](../../../src/main/java/team/sprintory_backend/project/models/ProjectLifecycleState.java#L4) `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [ProjectService.list](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L117).

## Operation 3

**GET `/api/v1/projects/{projectId}`** — Get a project.

Handler: [ProjectController.get](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L72). Return declaration: `ProjectResponse` — [ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectService.get](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L153).

## Operation 4

**PATCH `/api/v1/projects/{projectId}`** — Change a project's name and description (Project Manager / workspace admin).

Handler: [ProjectController.update](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L79). Return declaration: `ProjectResponse` — [ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `UpdateProjectRequest` — [UpdateProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/UpdateProjectRequest.java#L12) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectService.update](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L163).

## Operation 5

**GET `/api/v1/projects/{projectId}/board`** — Get the board with its columns and task counts.

Handler: [ProjectController.board](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L88). Return declaration: `ProjectBoardResponse` — [ProjectBoardResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardResponse.java#L11). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectBoardService.get](../../../src/main/java/team/sprintory_backend/project/services/ProjectBoardService.java#L60).

## Operation 6

**GET `/api/v1/projects/{projectId}/members`** — List or search the members of a project.

Handler: [ProjectController.listMembers](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L96). Return declaration: `PageResponse<ProjectMemberResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [ProjectMemberResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectMemberResponse.java#L10). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `q` | `String` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [ProjectService.listMembers](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L208).

## Operation 7

**POST `/api/v1/projects/{projectId}/members`** — Add people to a project (Project Manager / workspace admin).

Handler: [ProjectController.addMembers](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L105). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `AddProjectMembersRequest` — [AddProjectMembersRequest](../../../src/main/java/team/sprintory_backend/project/dto/AddProjectMembersRequest.java#L10) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectService.addMembers](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L220).

## Operation 8

**POST `/api/v1/projects/{projectId}/teams`** — Add a whole team to a project (Project Manager / workspace admin).

Handler: [ProjectController.addTeam](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L115). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `AddTeamToProjectRequest` — [AddTeamToProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/AddTeamToProjectRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectService.addTeam](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L244).

## Operation 9

**PUT `/api/v1/projects/{projectId}/members/{userId}/roles`** — Set a member's project roles (Project Manager / workspace admin).

Handler: [ProjectController.setRoles](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L125). Return declaration: `ProjectMemberResponse` — [ProjectMemberResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectMemberResponse.java#L10). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `userId` | `Long` `@PathVariable` |
| `request` | `SetProjectRolesRequest` — [SetProjectRolesRequest](../../../src/main/java/team/sprintory_backend/project/dto/SetProjectRolesRequest.java#L12) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectService.setRoles](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L297).

## Operation 10

**DELETE `/api/v1/projects/{projectId}/members/{userId}`** — Remove a person from a project (Project Manager / workspace admin).

Handler: [ProjectController.removeMember](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java#L134). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `userId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectService.removeMember](../../../src/main/java/team/sprintory_backend/project/services/ProjectService.java#L265).
