# schedule — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## ScheduleConflict

Record — [team.sprintory_backend.schedule.dto.ScheduleConflict](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleConflict.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `ScheduleConflictType` | — |
| `taskIds` | `List<Long>` | — |
| `dependencyId` | `Long` | — |
| `milestoneId` | `Long` | — |
| `message` | `String` | — |

## ScheduleConflictDetail

Record — [team.sprintory_backend.schedule.dto.ScheduleConflictDetail](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleConflictDetail.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `ScheduleConflictType` | — |
| `taskIds` | `List<Long>` | — |
| `dependencyId` | `Long` | — |
| `milestoneId` | `Long` | — |
| `message` | `String` | — |
| `blocker` | `Blocker` | `@JsonInclude(JsonInclude.Include.NON_NULL)` |
| `blocked` | `Blocked` | `@JsonInclude(JsonInclude.Include.NON_NULL)` |
| `milestone` | `Milestone` | `@JsonInclude(JsonInclude.Include.NON_NULL)` |

## ScheduleConflictDetail.Blocked

Record — [team.sprintory_backend.schedule.dto.ScheduleConflictDetail.Blocked](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleConflictDetail.java#L21).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `startDate` | `LocalDate` | — |

## ScheduleConflictDetail.Blocker

Record — [team.sprintory_backend.schedule.dto.ScheduleConflictDetail.Blocker](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleConflictDetail.java#L19).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `dueDate` | `LocalDate` | — |

## ScheduleConflictDetail.Milestone

Record — [team.sprintory_backend.schedule.dto.ScheduleConflictDetail.Milestone](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleConflictDetail.java#L23).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `targetDate` | `LocalDate` | — |

## ScheduleConflictType

Enum — [team.sprintory_backend.schedule.dto.ScheduleConflictType](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleConflictType.java#L3).

Values: `DEPENDENCY`, `MILESTONE`.

## ScheduleDependency

Record — [team.sprintory_backend.schedule.dto.ScheduleDependency](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleDependency.java#L3).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `blockerId` | `Long` | — |
| `blockedId` | `Long` | — |

## ScheduleMilestone

Record — [team.sprintory_backend.schedule.dto.ScheduleMilestone](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleMilestone.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `targetDate` | `LocalDate` | — |

## ScheduleResponse

Record — [team.sprintory_backend.schedule.dto.ScheduleResponse](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `today` | `LocalDate` | — |
| `earliestStartDate` | `LocalDate` | — |
| `latestDueDate` | `LocalDate` | — |
| `canEditDates` | `boolean` | — |
| `milestonesAvailable` | `boolean` | — |
| `tasks` | `List<ScheduleTask>` | — |
| `dependencies` | `List<ScheduleDependency>` | — |
| `milestones` | `List<ScheduleMilestone>` | — |
| `conflicts` | `List<ScheduleConflict>` | — |
| `unscheduled` | `List<UnscheduledTask>` | — |

## ScheduleTask

Record — [team.sprintory_backend.schedule.dto.ScheduleTask](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleTask.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `startDate` | `LocalDate` | — |
| `dueDate` | `LocalDate` | — |
| `statusCategory` | `BoardColumnCategory` | — |
| `statusId` | `Long` | — |
| `statusName` | `String` | — |
| `type` | `TaskType` | — |
| `assigneeId` | `Long` | — |
| `assignee` | `String` | — |
| `sprintId` | `Long` | — |
| `milestoneId` | `Long` | — |
| `assignees` | `List<UserRef>` | — |

Constructor handling: [line 15](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleTask.java#L15).

## UnscheduledTask

Record — [team.sprintory_backend.schedule.dto.UnscheduledTask](../../../src/main/java/team/sprintory_backend/schedule/dto/UnscheduledTask.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `type` | `TaskType` | — |
| `statusCategory` | `BoardColumnCategory` | — |
| `statusId` | `Long` | — |
| `statusName` | `String` | — |
| `assigneeId` | `Long` | — |
| `assignee` | `String` | — |
| `sprintId` | `Long` | — |
| `milestoneId` | `Long` | — |
| `blockerKeys` | `List<String>` | — |
| `blockedTaskKeys` | `List<String>` | — |
| `hint` | `String` | — |
| `assignees` | `List<team.sprintory_backend.common.dto.UserRef>` | — |
