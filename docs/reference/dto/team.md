# team — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## AddTeamMembersRequest

Record — [team.sprintory_backend.team.dto.AddTeamMembersRequest](../../../src/main/java/team/sprintory_backend/team/dto/AddTeamMembersRequest.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userIds` | `List<@NotNull Long>` | `@NotEmpty @Size(max = 100)` |

## CreateTeamRequest

Record — [team.sprintory_backend.team.dto.CreateTeamRequest](../../../src/main/java/team/sprintory_backend/team/dto/CreateTeamRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = 100)` |

## TeamMemberResponse

Record — [team.sprintory_backend.team.dto.TeamMemberResponse](../../../src/main/java/team/sprintory_backend/team/dto/TeamMemberResponse.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `firstName` | `String` | — |
| `lastName` | `String` | — |
| `email` | `String` | — |

## TeamResponse

Record — [team.sprintory_backend.team.dto.TeamResponse](../../../src/main/java/team/sprintory_backend/team/dto/TeamResponse.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `workspaceId` | `Long` | — |
| `name` | `String` | — |

## UpdateTeamRequest

Record — [team.sprintory_backend.team.dto.UpdateTeamRequest](../../../src/main/java/team/sprintory_backend/team/dto/UpdateTeamRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = 100)` |
