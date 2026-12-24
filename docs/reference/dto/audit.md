# audit — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## ChangeSource

Enum — [team.sprintory_backend.audit.ChangeSource](../../../src/main/java/team/sprintory_backend/audit/ChangeSource.java#L7).

Values: `ASSISTANT`.

## AuditActorResponse

Record — [team.sprintory_backend.audit.dto.AuditActorResponse](../../../src/main/java/team/sprintory_backend/audit/dto/AuditActorResponse.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `email` | `String` | — |

## AuditLogEntryResponse

Record — [team.sprintory_backend.audit.dto.AuditLogEntryResponse](../../../src/main/java/team/sprintory_backend/audit/dto/AuditLogEntryResponse.java#L15).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `occurredAt` | `Instant` | — |
| `action` | `AuditAction` | — |
| `area` | `AuditArea` | — |
| `actor` | `Actor` | — |
| `target` | `Target` | — |
| `project` | `ProjectRef` | — |
| `changes` | `List<Change>` | — |
| `source` | `ChangeSource` | — |

## AuditLogEntryResponse.Actor

Record — [team.sprintory_backend.audit.dto.AuditLogEntryResponse.Actor](../../../src/main/java/team/sprintory_backend/audit/dto/AuditLogEntryResponse.java#L19).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `email` | `String` | — |

## AuditLogEntryResponse.Change

Record — [team.sprintory_backend.audit.dto.AuditLogEntryResponse.Change](../../../src/main/java/team/sprintory_backend/audit/dto/AuditLogEntryResponse.java#L28).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `field` | `String` | — |
| `oldValue` | `String` | — |
| `newValue` | `String` | — |

## AuditLogEntryResponse.ProjectRef

Record — [team.sprintory_backend.audit.dto.AuditLogEntryResponse.ProjectRef](../../../src/main/java/team/sprintory_backend/audit/dto/AuditLogEntryResponse.java#L25).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

## AuditLogEntryResponse.Target

Record — [team.sprintory_backend.audit.dto.AuditLogEntryResponse.Target](../../../src/main/java/team/sprintory_backend/audit/dto/AuditLogEntryResponse.java#L22).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `AuditTargetType` | — |
| `id` | `Long` | — |
| `name` | `String` | — |

## AuditLogFilters

Record — [team.sprintory_backend.audit.dto.AuditLogFilters](../../../src/main/java/team/sprintory_backend/audit/dto/AuditLogFilters.java#L18).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `from` | `Instant` | — |
| `to` | `Instant` | — |
| `actorId` | `Long` | — |
| `projectId` | `Long` | — |
| `actions` | `Set<AuditAction>` | — |

Constructor handling: [line 20](../../../src/main/java/team/sprintory_backend/audit/dto/AuditLogFilters.java#L20).

## AuditAction

Enum — [team.sprintory_backend.audit.models.AuditAction](../../../src/main/java/team/sprintory_backend/audit/models/AuditAction.java#L7).

Values: `WORKSPACE_RENAMED`, `MEMBER_INVITED`, `MEMBER_JOINED`, `MEMBER_REMOVED`, `MEMBER_LEFT`, `WORKSPACE_ROLE_CHANGED`, `AI_SETTINGS_UPDATED`, `WORKSPACE_ARCHIVED`, `WORKSPACE_RESTORED`, `TEAM_CREATED`, `TEAM_RENAMED`, `TEAM_DELETED`, `TEAM_MEMBER_ADDED`, `TEAM_MEMBER_REMOVED`, `PROJECT_CREATED`, `PROJECT_SETTINGS_CHANGED`, `PROJECT_MEMBER_ADDED`, `PROJECT_MEMBER_REMOVED`, `PROJECT_ROLES_CHANGED`, `BOARD_COLUMN_DELETED`, `JIRA_IMPORTED`, `SPRINT_STARTED`, `SPRINT_DELETED`, `SPRINT_COMPLETED`, `SPRINT_CANCELLED`, `RETRO_CLOSED`, `MILESTONE_CREATED`, `MILESTONE_UPDATED`, `MILESTONE_DELETED`, `MILESTONE_RESTORED`, `ALLOCATION_CREATED`, `ALLOCATION_UPDATED`, `ALLOCATION_DELETED`, `REPORT_EXPORTED`, `GITHUB_REPOSITORY_CONNECTED`, `GITHUB_REPOSITORY_DISCONNECTED`, `GITHUB_AUTO_MOVE_CHANGED`, `SLACK_CHANNEL_CONNECTED`, `SLACK_CHANNEL_DISCONNECTED`, `SLACK_SWITCHES_CHANGED`, `GITHUB_BRANCH_COMMITS_CHANGED`, `PROJECT_LIFECYCLE_CHANGED`, `PROJECT_FILE_DELETED`, `TASK_DELETED`, `TASK_RESTORED`, `PASSWORD_RESET`, `LOGIN_FAILED_REPEATED`.

## AuditArea

Enum — [team.sprintory_backend.audit.models.AuditArea](../../../src/main/java/team/sprintory_backend/audit/models/AuditArea.java#L4).

Values: `WORKSPACE`, `TEAM`, `PROJECT`, `TASK`, `SECURITY`.

## AuditTargetType

Enum — [team.sprintory_backend.audit.models.AuditTargetType](../../../src/main/java/team/sprintory_backend/audit/models/AuditTargetType.java#L4).

Values: `WORKSPACE`, `TEAM`, `PROJECT`, `SPRINT`, `MILESTONE`, `PROJECT_FILE`, `TASK`, `USER`, `INVITATION`.
