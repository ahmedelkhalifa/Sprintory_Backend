# workspace — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## ChangeWorkspaceRoleRequest

Record — [team.sprintory_backend.workspace.dto.ChangeWorkspaceRoleRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/ChangeWorkspaceRoleRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `role` | `Role` | `@NotNull` |

## CreateWorkspaceRequest

Record — [team.sprintory_backend.workspace.dto.CreateWorkspaceRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/CreateWorkspaceRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = 100)` |

## InvitationLookupResponse

Record — [team.sprintory_backend.workspace.dto.InvitationLookupResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/InvitationLookupResponse.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `workspaceName` | `String` | — |
| `email` | `String` | — |

## InvitationTokenRequest

Record — [team.sprintory_backend.workspace.dto.InvitationTokenRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/InvitationTokenRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `token` | `String` | `@NotBlank` |

## InvitationsSentResponse

Record — [team.sprintory_backend.workspace.dto.InvitationsSentResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/InvitationsSentResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `invited` | `List<String>` | — |
| `alreadyMembers` | `List<String>` | — |

## InviteMembersRequest

Record — [team.sprintory_backend.workspace.dto.InviteMembersRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/InviteMembersRequest.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `emails` | `List<@NotBlank @Email String>` | `@NotEmpty @Size(max = 50)` |

## UpdateWorkspaceRequest

Record — [team.sprintory_backend.workspace.dto.UpdateWorkspaceRequest](../../../src/main/java/team/sprintory_backend/workspace/dto/UpdateWorkspaceRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = 100)` |

## WorkspaceMemberResponse

Record — [team.sprintory_backend.workspace.dto.WorkspaceMemberResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceMemberResponse.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `firstName` | `String` | — |
| `lastName` | `String` | — |
| `email` | `String` | — |
| `role` | `Role` | — |

## WorkspaceResponse

Record — [team.sprintory_backend.workspace.dto.WorkspaceResponse](../../../src/main/java/team/sprintory_backend/workspace/dto/WorkspaceResponse.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `slug` | `String` | — |
| `role` | `Role` | — |
| `archivedAt` | `Instant` | — |
