# Teams — REST reference

8 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/workspaces/{workspaceId}/teams` | [Create a team (workspace admin)](#operation-1) | 201 |
| GET | `/api/v1/workspaces/{workspaceId}/teams` | [List or search teams (workspace admins see all, members only their own)](#operation-2) | 200 |
| GET | `/api/v1/teams/{teamId}` | [Get a team (workspace admin or team member)](#operation-3) | 200 |
| PATCH | `/api/v1/teams/{teamId}` | [Rename a team (workspace admin)](#operation-4) | 200 |
| DELETE | `/api/v1/teams/{teamId}` | [Delete a team (workspace admin)](#operation-5) | 204 |
| GET | `/api/v1/teams/{teamId}/members` | [List or search the members of a team (workspace admin or team member)](#operation-6) | 200 |
| POST | `/api/v1/teams/{teamId}/members` | [Add people to a team (workspace admin)](#operation-7) | 204 |
| DELETE | `/api/v1/teams/{teamId}/members/{userId}` | [Remove a person from a team (workspace admin)](#operation-8) | 204 |

## Operation 1

**POST `/api/v1/workspaces/{workspaceId}/teams`** — Create a team (workspace admin).

Handler: [TeamController.create](../../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java#L42). Return declaration: `ResponseEntity<TeamResponse>` — [TeamResponse](../../../src/main/java/team/sprintory_backend/team/dto/TeamResponse.java#L5). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `request` | `CreateTeamRequest` — [CreateTeamRequest](../../../src/main/java/team/sprintory_backend/team/dto/CreateTeamRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [TeamService.create](../../../src/main/java/team/sprintory_backend/team/services/TeamService.java#L52).

## Operation 2

**GET `/api/v1/workspaces/{workspaceId}/teams`** — List or search teams (workspace admins see all, members only their own).

Handler: [TeamController.list](../../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java#L53). Return declaration: `PageResponse<TeamResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [TeamResponse](../../../src/main/java/team/sprintory_backend/team/dto/TeamResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `q` | `String` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [TeamService.list](../../../src/main/java/team/sprintory_backend/team/services/TeamService.java#L66).

## Operation 3

**GET `/api/v1/teams/{teamId}`** — Get a team (workspace admin or team member).

Handler: [TeamController.get](../../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java#L62). Return declaration: `TeamResponse` — [TeamResponse](../../../src/main/java/team/sprintory_backend/team/dto/TeamResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `teamId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TeamService.get](../../../src/main/java/team/sprintory_backend/team/services/TeamService.java#L76).

## Operation 4

**PATCH `/api/v1/teams/{teamId}`** — Rename a team (workspace admin).

Handler: [TeamController.rename](../../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java#L68). Return declaration: `TeamResponse` — [TeamResponse](../../../src/main/java/team/sprintory_backend/team/dto/TeamResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `teamId` | `Long` `@PathVariable` |
| `request` | `UpdateTeamRequest` — [UpdateTeamRequest](../../../src/main/java/team/sprintory_backend/team/dto/UpdateTeamRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [TeamService.rename](../../../src/main/java/team/sprintory_backend/team/services/TeamService.java#L87).

## Operation 5

**DELETE `/api/v1/teams/{teamId}`** — Delete a team (workspace admin).

Handler: [TeamController.delete](../../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java#L76). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `teamId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TeamService.delete](../../../src/main/java/team/sprintory_backend/team/services/TeamService.java#L103).

## Operation 6

**GET `/api/v1/teams/{teamId}/members`** — List or search the members of a team (workspace admin or team member).

Handler: [TeamController.listMembers](../../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java#L85). Return declaration: `PageResponse<TeamMemberResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [TeamMemberResponse](../../../src/main/java/team/sprintory_backend/team/dto/TeamMemberResponse.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `teamId` | `Long` `@PathVariable` |
| `q` | `String` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [TeamService.listMembers](../../../src/main/java/team/sprintory_backend/team/services/TeamService.java#L80).

## Operation 7

**POST `/api/v1/teams/{teamId}/members`** — Add people to a team (workspace admin).

Handler: [TeamController.addMembers](../../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java#L94). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `teamId` | `Long` `@PathVariable` |
| `request` | `AddTeamMembersRequest` — [AddTeamMembersRequest](../../../src/main/java/team/sprintory_backend/team/dto/AddTeamMembersRequest.java#L10) `@Valid @RequestBody` |

Direct domain delegate(s): [TeamService.addMembers](../../../src/main/java/team/sprintory_backend/team/services/TeamService.java#L117).

## Operation 8

**DELETE `/api/v1/teams/{teamId}/members/{userId}`** — Remove a person from a team (workspace admin).

Handler: [TeamController.removeMember](../../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java#L103). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `teamId` | `Long` `@PathVariable` |
| `userId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TeamService.removeMember](../../../src/main/java/team/sprintory_backend/team/services/TeamService.java#L136).
