# task — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## CreateSubtaskRequest

Record — [team.sprintory_backend.task.dto.CreateSubtaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/CreateSubtaskRequest.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `title` | `String` | `@NotBlank @Size(max = 255)` |
| `assigneeId` | `Long` | `@Positive` |
| `statusId` | `Long` | `@Positive` |
| `estimateMinutes` | `Integer` | `@Positive` |
| `labels` | `List<@NotBlank @Size(max = 50) String>` | `@Size(max = 20)` |
| `description` | `String` | — |
| `assigneeIds` | `List<@jakarta.validation.constraints.NotNull @Positive Long>` | — |

Constructor handling: [line 22](../../../src/main/java/team/sprintory_backend/task/dto/CreateSubtaskRequest.java#L22), [line 32](../../../src/main/java/team/sprintory_backend/task/dto/CreateSubtaskRequest.java#L32).

## CreateTaskRequest

Record — [team.sprintory_backend.task.dto.CreateTaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/CreateTaskRequest.java#L17).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `title` | `String` | `@NotBlank @Size(max = 255)` |
| `type` | `TaskType` | — |
| `priority` | `TaskPriority` | — |
| `assigneeId` | `Long` | `@Positive` |
| `estimate` | `Integer` | `@PositiveOrZero` |
| `labels` | `List<@NotBlank @Size(max = 50) String>` | `@Size(max = 20)` |
| `description` | `String` | — |
| `startDate` | `LocalDate` | — |
| `dueDate` | `LocalDate` | — |
| `assigneeIds` | `List<@jakarta.validation.constraints.NotNull @Positive Long>` | — |

Constructor handling: [line 29](../../../src/main/java/team/sprintory_backend/task/dto/CreateTaskRequest.java#L29), [line 41](../../../src/main/java/team/sprintory_backend/task/dto/CreateTaskRequest.java#L41).

## MoveTaskRequest

Record — [team.sprintory_backend.task.dto.MoveTaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/MoveTaskRequest.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `statusId` | `Long` | `@NotNull @Positive` |
| `afterTaskId` | `Long` | `@Positive` |
| `confirmOpenSubtasks` | `Boolean` | — |
| `confirmBlocked` | `Boolean` | — |

Constructor handling: [line 16](../../../src/main/java/team/sprintory_backend/task/dto/MoveTaskRequest.java#L16), [line 20](../../../src/main/java/team/sprintory_backend/task/dto/MoveTaskRequest.java#L20), [line 24](../../../src/main/java/team/sprintory_backend/task/dto/MoveTaskRequest.java#L24).

## ReorderBacklogRequest

Record — [team.sprintory_backend.task.dto.ReorderBacklogRequest](../../../src/main/java/team/sprintory_backend/task/dto/ReorderBacklogRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `afterTaskId` | `Long` | `@Positive` |

## TaskHistoryEntryResponse

Record — [team.sprintory_backend.task.dto.TaskHistoryEntryResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskHistoryEntryResponse.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `type` | `TaskHistoryType` | — |
| `field` | `TaskHistoryField` | — |
| `oldValue` | `String` | — |
| `newValue` | `String` | — |
| `refId` | `Long` | — |
| `actor` | `Actor` | — |
| `occurredAt` | `Instant` | — |
| `source` | `ChangeSource` | — |

## TaskHistoryEntryResponse.Actor

Record — [team.sprintory_backend.task.dto.TaskHistoryEntryResponse.Actor](../../../src/main/java/team/sprintory_backend/task/dto/TaskHistoryEntryResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

## TaskResponse

Record — [team.sprintory_backend.task.dto.TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `projectId` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `type` | `TaskType` | — |
| `priority` | `TaskPriority` | — |
| `statusId` | `Long` | — |
| `statusName` | `String` | — |
| `assigneeId` | `Long` | — |
| `estimate` | `Integer` | — |
| `labels` | `List<String>` | — |
| `description` | `String` | — |
| `sprintId` | `Long` | — |
| `createdAt` | `Instant` | — |
| `updatedAt` | `Instant` | — |
| `wipWarning` | `WipWarning` | — |
| `parentTaskId` | `Long` | — |
| `estimateMinutes` | `Integer` | — |
| `subtaskTotal` | `int` | — |
| `subtaskDone` | `int` | — |
| `carriedOverCount` | `int` | — |
| `blocked` | `boolean` | — |
| `openBlockers` | `List<DependencyTaskSummary>` | — |
| `startDate` | `LocalDate` | — |
| `dueDate` | `LocalDate` | — |
| `milestone` | `MilestoneSummary` | — |
| `pullRequest` | `PullRequestSummary` | — |
| `closedAsWontDo` | `boolean` | — |
| `assigneeIds` | `List<Long>` | — |
| `riskLevel` | `InsightSeverity` | — |

Constructor handling: [line 53](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L53), [line 66](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L66).

## UpdateSubtaskRequest

Record — [team.sprintory_backend.task.dto.UpdateSubtaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/UpdateSubtaskRequest.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `title` | `String` | `@Size(max = 255)` |
| `assigneeId` | `Long` | `@Positive` |
| `statusId` | `Long` | `@Positive` |
| `estimateMinutes` | `Integer` | `@Positive` |
| `clearAssignee` | `Boolean` | — |
| `clearEstimateMinutes` | `Boolean` | — |
| `labels` | `List<@NotBlank @Size(max = 50) String>` | `@Size(max = 20)` |
| `description` | `String` | — |
| `clearDescription` | `Boolean` | — |
| `assigneeIds` | `List<@jakarta.validation.constraints.NotNull @Positive Long>` | — |

Constructor handling: [line 26](../../../src/main/java/team/sprintory_backend/task/dto/UpdateSubtaskRequest.java#L26), [line 38](../../../src/main/java/team/sprintory_backend/task/dto/UpdateSubtaskRequest.java#L38), [line 45](../../../src/main/java/team/sprintory_backend/task/dto/UpdateSubtaskRequest.java#L45).

## UpdateTaskRequest

Record — [team.sprintory_backend.task.dto.UpdateTaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/UpdateTaskRequest.java#L19).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `title` | `String` | `@Size(max = 255)` |
| `type` | `TaskType` | — |
| `priority` | `TaskPriority` | — |
| `statusId` | `Long` | `@Positive` |
| `assigneeId` | `Long` | `@Positive` |
| `estimate` | `Integer` | `@PositiveOrZero` |
| `labels` | `List<@NotBlank @Size(max = 50) String>` | `@Size(max = 20)` |
| `description` | `String` | — |
| `clearAssignee` | `Boolean` | — |
| `clearEstimate` | `Boolean` | — |
| `clearDescription` | `Boolean` | — |
| `confirmOpenSubtasks` | `Boolean` | — |
| `confirmBlocked` | `Boolean` | — |
| `startDate` | `LocalDate` | — |
| `dueDate` | `LocalDate` | — |
| `clearDates` | `Boolean` | — |
| `confirmScheduleConflict` | `Boolean` | — |
| `assigneeIds` | `List<@jakarta.validation.constraints.NotNull @Positive Long>` | — |

Constructor handling: [line 39](../../../src/main/java/team/sprintory_backend/task/dto/UpdateTaskRequest.java#L39), [line 59](../../../src/main/java/team/sprintory_backend/task/dto/UpdateTaskRequest.java#L59), [line 69](../../../src/main/java/team/sprintory_backend/task/dto/UpdateTaskRequest.java#L69), [line 83](../../../src/main/java/team/sprintory_backend/task/dto/UpdateTaskRequest.java#L83), [line 91](../../../src/main/java/team/sprintory_backend/task/dto/UpdateTaskRequest.java#L91).

## WipWarning

Record — [team.sprintory_backend.task.dto.WipWarning](../../../src/main/java/team/sprintory_backend/task/dto/WipWarning.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `columnId` | `Long` | — |
| `count` | `long` | — |
| `limit` | `int` | — |
| `message` | `String` | — |

## TaskHistoryField

Enum — [team.sprintory_backend.task.models.TaskHistoryField](../../../src/main/java/team/sprintory_backend/task/models/TaskHistoryField.java#L8).

Values: `TITLE`, `TYPE`, `PRIORITY`, `STATUS`, `ASSIGNEE`, `ESTIMATE`, `ESTIMATE_MINUTES`, `LABELS`, `DESCRIPTION`, `START_DATE`, `DUE_DATE`, `MILESTONE`, `RESOLUTION`.

## TaskHistoryType

Enum — [team.sprintory_backend.task.models.TaskHistoryType](../../../src/main/java/team/sprintory_backend/task/models/TaskHistoryType.java#L7).

Values: `CREATED`, `FIELD_CHANGED`, `COMMENT_DELETED`, `SUBTASK_ADDED`, `SUBTASK_REMOVED`, `RESTORED`, `ATTACHMENT_ADDED`, `ATTACHMENT_REMOVED`, `SPRINT_SCOPE_CHANGED`, `CARRIED_OVER`, `DEPENDENCY_ADDED`, `DEPENDENCY_REMOVED`, `TIME_ENTRY_ADDED`, `TIME_ENTRY_CHANGED`, `TIME_ENTRY_DELETED`, `PROJECT_FILE_ATTACHED`, `PROJECT_FILE_DETACHED`.

## TaskPriority

Enum — [team.sprintory_backend.task.models.TaskPriority](../../../src/main/java/team/sprintory_backend/task/models/TaskPriority.java#L4).

Values: `HIGHEST`, `HIGH`, `MEDIUM`, `LOW`, `LOWEST`.

## TaskType

Enum — [team.sprintory_backend.task.models.TaskType](../../../src/main/java/team/sprintory_backend/task/models/TaskType.java#L4).

Values: `STORY`, `TASK`, `BUG`.
