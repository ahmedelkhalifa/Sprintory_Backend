# retro — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## RetroActionRequest

Record — [team.sprintory_backend.retro.dto.RetroActionRequest](../../../src/main/java/team/sprintory_backend/retro/dto/RetroActionRequest.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `title` | `String` | `@NotBlank @Size(max = 255)` |
| `ownerId` | `Long` | `@NotNull` |
| `itemId` | `Long` | — |
| `sprintId` | `Long` | — |

## RetroActionResponse

Record — [team.sprintory_backend.retro.dto.RetroActionResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroActionResponse.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `itemId` | `Long` | — |
| `createdAt` | `Instant` | — |
| `task` | `TaskRef` | — |

## RetroActionResponse.TaskRef

Record — [team.sprintory_backend.retro.dto.RetroActionResponse.TaskRef](../../../src/main/java/team/sprintory_backend/retro/dto/RetroActionResponse.java#L17).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `statusName` | `String` | — |
| `statusCategory` | `BoardColumnCategory` | — |
| `assignee` | `RetroUser` | — |
| `sprintId` | `Long` | — |
| `sprintName` | `String` | — |
| `deleted` | `boolean` | — |
| `assignees` | `java.util.List<RetroUser>` | — |

Constructor handling: [line 27](../../../src/main/java/team/sprintory_backend/retro/dto/RetroActionResponse.java#L27).

## RetroItemRequest

Record — [team.sprintory_backend.retro.dto.RetroItemRequest](../../../src/main/java/team/sprintory_backend/retro/dto/RetroItemRequest.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `column` | `RetroColumn` | `@NotNull` |
| `body` | `String` | `@NotBlank` |

## RetroItemResponse

Record — [team.sprintory_backend.retro.dto.RetroItemResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroItemResponse.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `column` | `RetroColumn` | — |
| `author` | `RetroUser` | — |
| `body` | `String` | — |
| `mentions` | `List<CommentResponse.MentionName>` | — |
| `createdAt` | `Instant` | — |
| `editedAt` | `Instant` | — |
| `voteCount` | `int` | — |
| `votedByMe` | `boolean` | — |
| `canEdit` | `boolean` | — |
| `canDelete` | `boolean` | — |

## RetroResponse

Record — [team.sprintory_backend.retro.dto.RetroResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `projectId` | `Long` | — |
| `title` | `String` | — |
| `status` | `RetroStatus` | — |
| `createdAt` | `Instant` | — |
| `createdBy` | `RetroUser` | — |
| `closedAt` | `Instant` | — |
| `closedBy` | `RetroUser` | — |
| `sprint` | `SprintSummary` | — |
| `items` | `List<RetroItemResponse>` | — |
| `votesPerMember` | `int` | — |
| `votesLeft` | `int` | — |
| `actions` | `List<RetroActionResponse>` | — |
| `previousActions` | `PreviousActions` | — |
| `canContribute` | `boolean` | — |
| `canManage` | `boolean` | — |

## RetroResponse.PreviousActions

Record — [team.sprintory_backend.retro.dto.RetroResponse.PreviousActions](../../../src/main/java/team/sprintory_backend/retro/dto/RetroResponse.java#L53).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `retroId` | `Long` | — |
| `sprintName` | `String` | — |
| `actions` | `List<RetroActionResponse>` | — |

## RetroResponse.SprintSummary

Record — [team.sprintory_backend.retro.dto.RetroResponse.SprintSummary](../../../src/main/java/team/sprintory_backend/retro/dto/RetroResponse.java#L34).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `status` | `SprintStatus` | — |
| `goal` | `String` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `completedAt` | `Instant` | — |
| `goalAchieved` | `SprintGoalAchieved` | — |
| `goalNote` | `String` | — |
| `cancelReason` | `String` | — |

## RetroUser

Record — [team.sprintory_backend.retro.dto.RetroUser](../../../src/main/java/team/sprintory_backend/retro/dto/RetroUser.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

## RetroVoteResponse

Record — [team.sprintory_backend.retro.dto.RetroVoteResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroVoteResponse.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `itemId` | `Long` | — |
| `voteCount` | `int` | — |
| `votedByMe` | `boolean` | — |
| `votesLeft` | `int` | — |

## RetroColumn

Enum — [team.sprintory_backend.retro.models.RetroColumn](../../../src/main/java/team/sprintory_backend/retro/models/RetroColumn.java#L7).

Values: `WENT_WELL`, `TO_IMPROVE`, `IDEAS`.

## RetroStatus

Enum — [team.sprintory_backend.retro.models.RetroStatus](../../../src/main/java/team/sprintory_backend/retro/models/RetroStatus.java#L4).

Values: `OPEN`, `CLOSED`.
