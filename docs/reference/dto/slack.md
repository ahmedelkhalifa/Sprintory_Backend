# slack — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## SlackAuthorization

Record — [team.sprintory_backend.slack.dto.SlackAuthorization](../../../src/main/java/team/sprintory_backend/slack/dto/SlackAuthorization.java#L3).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `authorizeUrl` | `String` | — |
| `state` | `String` | — |

## SlackCallbackRequest

Record — [team.sprintory_backend.slack.dto.SlackCallbackRequest](../../../src/main/java/team/sprintory_backend/slack/dto/SlackCallbackRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `code` | `String` | `@NotBlank @Size(max = 2048)` |
| `state` | `String` | `@NotBlank @Size(max = 128)` |

## SlackCancelRequest

Record — [team.sprintory_backend.slack.dto.SlackCancelRequest](../../../src/main/java/team/sprintory_backend/slack/dto/SlackCancelRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `state` | `String` | `@NotBlank @Size(max = 128)` |

## SlackChannel

Record — [team.sprintory_backend.slack.dto.SlackChannel](../../../src/main/java/team/sprintory_backend/slack/dto/SlackChannel.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `long` | — |
| `teamId` | `String` | — |
| `teamName` | `String` | — |
| `channelId` | `String` | — |
| `channelName` | `String` | — |
| `connectedById` | `Long` | — |
| `connectedByName` | `String` | — |
| `connectedAt` | `Instant` | — |
| `configurationUrl` | `String` | — |
| `status` | `String` | — |
| `sprintEvents` | `boolean` | — |
| `taskDone` | `boolean` | — |
| `projectLifecycle` | `boolean` | — |
| `taskCreatedAssigned` | `boolean` | — |
| `includeSubtasks` | `boolean` | — |
| `fileSync` | `boolean` | — |
| `fileSyncStatus` | `String` | — |

## SlackSettings

Record — [team.sprintory_backend.slack.dto.SlackSettings](../../../src/main/java/team/sprintory_backend/slack/dto/SlackSettings.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `configured` | `boolean` | — |
| `canManage` | `boolean` | — |
| `channels` | `List<SlackChannel>` | — |

## SlackSwitchRequest

Class — [team.sprintory_backend.slack.dto.SlackSwitchRequest](../../../src/main/java/team/sprintory_backend/slack/dto/SlackSwitchRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprintEvents` | `Boolean` | `@NotNull` |
| `taskDone` | `Boolean` | `@NotNull` |
| `projectLifecycle` | `Boolean` | `@NotNull` |
| `taskCreatedAssigned` | `Boolean` | `@NotNull` |
| `includeSubtasks` | `Boolean` | `@NotNull` |
| `fileSync` | `Boolean` | — |

## SlackSwitches

Record — [team.sprintory_backend.slack.dto.SlackSwitches](../../../src/main/java/team/sprintory_backend/slack/dto/SlackSwitches.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprintEvents` | `boolean` | — |
| `taskDone` | `boolean` | — |
| `projectLifecycle` | `boolean` | — |
| `taskCreatedAssigned` | `boolean` | — |
| `includeSubtasks` | `boolean` | — |
| `fileSync` | `boolean` | — |

Constructor handling: [line 7](../../../src/main/java/team/sprintory_backend/slack/dto/SlackSwitches.java#L7).

## SlackEventKind

Enum — [team.sprintory_backend.slack.models.SlackEventKind](../../../src/main/java/team/sprintory_backend/slack/models/SlackEventKind.java#L3).

Values: `SPRINT`, `TASK_DONE`, `LIFECYCLE`, `TASK_CREATED_ASSIGNED`.
