# notification — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## NotificationPreferenceResponse

Record — [team.sprintory_backend.notification.dto.NotificationPreferenceResponse](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationPreferenceResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `category` | `NotificationCategory` | — |
| `inApp` | `boolean` | — |
| `email` | `boolean` | — |
| `locked` | `boolean` | — |
| `defaultInApp` | `boolean` | — |
| `defaultEmail` | `boolean` | — |

## NotificationPreferencesResponse

Record — [team.sprintory_backend.notification.dto.NotificationPreferencesResponse](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationPreferencesResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `preferences` | `List<NotificationPreferenceResponse>` | — |

## NotificationResponse

Record — [team.sprintory_backend.notification.dto.NotificationResponse](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `type` | `NotificationType` | — |
| `category` | `NotificationCategory` | — |
| `createdAt` | `Instant` | — |
| `read` | `boolean` | — |
| `readAt` | `Instant` | — |
| `message` | `String` | — |
| `excerpt` | `String` | — |
| `actor` | `Actor` | — |
| `workspace` | `WorkspaceRef` | — |
| `project` | `ProjectRef` | — |
| `task` | `TaskRef` | — |
| `sprint` | `SprintRef` | — |

## NotificationResponse.Actor

Record — [team.sprintory_backend.notification.dto.NotificationResponse.Actor](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationResponse.java#L28).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

## NotificationResponse.ProjectRef

Record — [team.sprintory_backend.notification.dto.NotificationResponse.ProjectRef](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationResponse.java#L32).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `name` | `String` | — |

## NotificationResponse.SprintRef

Record — [team.sprintory_backend.notification.dto.NotificationResponse.SprintRef](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationResponse.java#L37).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

## NotificationResponse.TaskRef

Record — [team.sprintory_backend.notification.dto.NotificationResponse.TaskRef](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationResponse.java#L34).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |

## NotificationResponse.WorkspaceRef

Record — [team.sprintory_backend.notification.dto.NotificationResponse.WorkspaceRef](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationResponse.java#L30).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

## NotificationTargetResponse

Record — [team.sprintory_backend.notification.dto.NotificationTargetResponse](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationTargetResponse.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `kind` | `Kind` | — |
| `workspaceId` | `Long` | — |
| `projectId` | `Long` | — |
| `taskId` | `Long` | — |
| `taskKey` | `String` | — |
| `sprintId` | `Long` | — |
| `channelId` | `Long` | — |
| `messageId` | `Long` | — |

## NotificationTargetResponse.Kind

Enum — [team.sprintory_backend.notification.dto.NotificationTargetResponse.Kind](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationTargetResponse.java#L11).

Values: `TASK`, `SPRINT`, `PROJECT`, `CHAT`, `NONE`.

## UnreadCountResponse

Record — [team.sprintory_backend.notification.dto.UnreadCountResponse](../../../src/main/java/team/sprintory_backend/notification/dto/UnreadCountResponse.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `count` | `long` | — |

## UpdateNotificationPreferencesRequest

Record — [team.sprintory_backend.notification.dto.UpdateNotificationPreferencesRequest](../../../src/main/java/team/sprintory_backend/notification/dto/UpdateNotificationPreferencesRequest.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `preferences` | `List<@NotNull @Valid Change>` | `@NotEmpty` |

## UpdateNotificationPreferencesRequest.Change

Record — [team.sprintory_backend.notification.dto.UpdateNotificationPreferencesRequest.Change](../../../src/main/java/team/sprintory_backend/notification/dto/UpdateNotificationPreferencesRequest.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `category` | `NotificationCategory` | `@NotNull` |
| `inApp` | `Boolean` | — |
| `email` | `Boolean` | — |

## WatchResponse

Record — [team.sprintory_backend.notification.dto.WatchResponse](../../../src/main/java/team/sprintory_backend/notification/dto/WatchResponse.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `watching` | `boolean` | — |

## EmailOutboxStatus

Enum — [team.sprintory_backend.notification.models.EmailOutboxStatus](../../../src/main/java/team/sprintory_backend/notification/models/EmailOutboxStatus.java#L4).

Values: `PENDING`, `SENT`, `FAILED`.

## NotificationCategory

Enum — [team.sprintory_backend.notification.models.NotificationCategory](../../../src/main/java/team/sprintory_backend/notification/models/NotificationCategory.java#L9).

Values: `ASSIGNMENT`, `MENTION`, `COMMENT`, `STATUS_CHANGE`, `PROJECT_MEMBERSHIP`, `SPRINT`, `INVITATION`, `SECURITY`.

## NotificationChannel

Enum — [team.sprintory_backend.notification.models.NotificationChannel](../../../src/main/java/team/sprintory_backend/notification/models/NotificationChannel.java#L4).

Values: `IN_APP`, `EMAIL`.

## NotificationType

Enum — [team.sprintory_backend.notification.models.NotificationType](../../../src/main/java/team/sprintory_backend/notification/models/NotificationType.java#L7).

Values: `TASK_ASSIGNED`, `TASK_STATUS_CHANGED`, `TASK_UNBLOCKED`, `GITHUB_MOVE_SKIPPED`, `TASK_COMMENTED`, `MENTIONED`, `PROJECT_MEMBER_ADDED`, `PROJECT_ROLES_CHANGED`, `PROJECT_LIFECYCLE_CHANGED`, `PROJECT_HANDOVER_READY`, `PROJECT_HANDOVER_FAILED`, `SLACK_NEEDS_RECONNECTING`, `SLACK_FILE_SYNC_NEEDS_ATTENTION`, `ALLOCATION_ADDED`, `ALLOCATION_CHANGED`, `ALLOCATION_REMOVED`, `SPRINT_STARTED`, `SPRINT_COMPLETED`, `SPRINT_CANCELLED`, `SPRINT_OVERDUE`, `RETRO_REMINDER`, `RETRO_OPENED`, `RETRO_CLOSED`, `WORKSPACE_INVITATION`, `PASSWORD_RESET`, `LOGIN_FAILED_REPEATED`.
