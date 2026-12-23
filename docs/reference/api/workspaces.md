# Workspaces — REST reference

13 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/workspaces/{workspaceId}/invitations` | [Invite people by email (workspace admin)](#operation-1) | 201 |
| POST | `/api/v1/invitations/lookup` | [Show an invitation before logging in](#operation-2) | 200 |
| POST | `/api/v1/invitations/accept` | [Accept an invitation and join the workspace](#operation-3) | 200 |
| POST | `/api/v1/workspaces` | [Create a workspace and become its admin](#operation-4) | 201 |
| GET | `/api/v1/workspaces` | [List my workspaces](#operation-5) | 200 |
| GET | `/api/v1/workspaces/{workspaceId}` | [Get a workspace](#operation-6) | 200 |
| GET | `/api/v1/workspaces/{workspaceId}/members` | [List or search the members of a workspace](#operation-7) | 200 |
| PATCH | `/api/v1/workspaces/{workspaceId}/members/{userId}` | [Change a member's workspace role (workspace admin)](#operation-8) | 200 |
| DELETE | `/api/v1/workspaces/{workspaceId}/members/{userId}` | [Remove a member (workspace admin), or leave the workspace](#operation-9) | 204 |
| PATCH | `/api/v1/workspaces/{workspaceId}` | [Rename a workspace (workspace admin)](#operation-10) | 200 |
| POST | `/api/v1/workspaces/{workspaceId}/archive` | [Archive a workspace (workspace admin)](#operation-11) | 200 |
| POST | `/api/v1/workspaces/{workspaceId}/restore` | [Restore an archived workspace (workspace admin)](#operation-12) | 200 |
| DELETE | `/api/v1/workspaces/{workspaceId}` | [Delete an archived workspace permanently (workspace admin)](#operation-13) | 204 |

## Operation 1

**POST `/api/v1/workspaces/{workspaceId}/invitations`** — Invite people by email (workspace admin).

Handler: [InvitationController.invite](../../../src/main/java/team/sprintory_backend/workspace/controllers/InvitationController.java#L37). Return declaration: `ResponseEntity<InvitationsSentResponse>` — [InvitationsSentResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/InvitationsSentResponse.java#L6). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `request` | `InviteMembersRequest` — [InviteMembersRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/InviteMembersRequest.java#L11) `@Valid @RequestBody` |

Direct domain delegate(s): [InvitationService.invite](../../../src/main/java/team/sprintory_backend/workspace/services/InvitationService.java#L74).

## Operation 2

**POST `/api/v1/invitations/lookup`** — Show an invitation before logging in.

Handler: [InvitationController.lookup](../../../src/main/java/team/sprintory_backend/workspace/controllers/InvitationController.java#L47). Return declaration: `InvitationLookupResponse` — [InvitationLookupResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/InvitationLookupResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `InvitationTokenRequest` — [InvitationTokenRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/InvitationTokenRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [InvitationService.lookup](../../../src/main/java/team/sprintory_backend/workspace/services/InvitationService.java#L102).

## Operation 3

**POST `/api/v1/invitations/accept`** — Accept an invitation and join the workspace.

Handler: [InvitationController.accept](../../../src/main/java/team/sprintory_backend/workspace/controllers/InvitationController.java#L54). Return declaration: `WorkspaceResponse` — [WorkspaceResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `InvitationTokenRequest` — [InvitationTokenRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/InvitationTokenRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [InvitationService.accept](../../../src/main/java/team/sprintory_backend/workspace/services/InvitationService.java#L108).

## Operation 4

**POST `/api/v1/workspaces`** — Create a workspace and become its admin.

Handler: [WorkspaceController.create](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L41). Return declaration: `ResponseEntity<WorkspaceResponse>` — [WorkspaceResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceResponse.java#L13). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `CreateWorkspaceRequest` — [CreateWorkspaceRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/CreateWorkspaceRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [WorkspaceService.create](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L65).

## Operation 5

**GET `/api/v1/workspaces`** — List my workspaces.

Handler: [WorkspaceController.listMine](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L50). Return declaration: `List<WorkspaceResponse>` — [WorkspaceResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [WorkspaceService.listMine](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L82).

## Operation 6

**GET `/api/v1/workspaces/{workspaceId}`** — Get a workspace.

Handler: [WorkspaceController.get](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L56). Return declaration: `WorkspaceResponse` — [WorkspaceResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [WorkspaceService.get](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L88).

## Operation 7

**GET `/api/v1/workspaces/{workspaceId}/members`** — List or search the members of a workspace.

Handler: [WorkspaceController.listMembers](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L64). Return declaration: `PageResponse<WorkspaceMemberResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [WorkspaceMemberResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceMemberResponse.java#L8). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `q` | `String` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [WorkspaceService.listMembers](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L93).

## Operation 8

**PATCH `/api/v1/workspaces/{workspaceId}/members/{userId}`** — Change a member's workspace role (workspace admin).

Handler: [WorkspaceController.changeMemberRole](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L74). Return declaration: `WorkspaceMemberResponse` — [WorkspaceMemberResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceMemberResponse.java#L8). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `userId` | `Long` `@PathVariable` |
| `request` | `ChangeWorkspaceRoleRequest` — [ChangeWorkspaceRoleRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/ChangeWorkspaceRoleRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [WorkspaceService.changeRole](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L145).

## Operation 9

**DELETE `/api/v1/workspaces/{workspaceId}/members/{userId}`** — Remove a member (workspace admin), or leave the workspace.

Handler: [WorkspaceController.removeMember](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L84). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `userId` | `Long` `@PathVariable` |

Direct domain delegate(s): [WorkspaceService.removeMember](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L173).

## Operation 10

**PATCH `/api/v1/workspaces/{workspaceId}`** — Rename a workspace (workspace admin).

Handler: [WorkspaceController.rename](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L93). Return declaration: `WorkspaceResponse` — [WorkspaceResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `request` | `UpdateWorkspaceRequest` — [UpdateWorkspaceRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/UpdateWorkspaceRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [WorkspaceService.rename](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L102).

## Operation 11

**POST `/api/v1/workspaces/{workspaceId}/archive`** — Archive a workspace (workspace admin).

Handler: [WorkspaceController.archive](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L101). Return declaration: `WorkspaceResponse` — [WorkspaceResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [WorkspaceService.archive](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L118).

## Operation 12

**POST `/api/v1/workspaces/{workspaceId}/restore`** — Restore an archived workspace (workspace admin).

Handler: [WorkspaceController.restore](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L108). Return declaration: `WorkspaceResponse` — [WorkspaceResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [WorkspaceService.restore](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L130).

## Operation 13

**DELETE `/api/v1/workspaces/{workspaceId}`** — Delete an archived workspace permanently (workspace admin).

Handler: [WorkspaceController.delete](../../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java#L116). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [WorkspaceService.delete](../../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java#L226).
