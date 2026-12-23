# report — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## DayCount

Record — [team.sprintory_backend.report.dto.DayCount](../../../src/main/java/team/sprintory_backend/report/dto/DayCount.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `day` | `LocalDate` | — |
| `count` | `long` | — |

## ProgressGroupRow

Record — [team.sprintory_backend.report.dto.ProgressGroupRow](../../../src/main/java/team/sprintory_backend/report/dto/ProgressGroupRow.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `TaskType` | — |
| `priority` | `TaskPriority` | — |
| `assigneeId` | `Long` | — |
| `assigneeName` | `String` | — |
| `category` | `BoardColumnCategory` | — |
| `tasks` | `long` | — |
| `points` | `long` | — |
| `unestimated` | `long` | — |

## ProgressReportResponse

Record — [team.sprintory_backend.report.dto.ProgressReportResponse](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `today` | `LocalDate` | — |
| `from` | `LocalDate` | — |
| `to` | `LocalDate` | — |
| `sprintId` | `Long` | — |
| `milestoneId` | `Long` | — |
| `summary` | `Summary` | — |
| `byType` | `List<TypeRow>` | — |
| `byPriority` | `List<PriorityRow>` | — |
| `byAssignee` | `List<AssigneeRow>` | — |
| `milestones` | `List<MilestoneRow>` | — |
| `risks` | `Risks` | — |
| `trend` | `List<TrendWeek>` | — |

## ProgressReportResponse.AssigneeRow

Record — [team.sprintory_backend.report.dto.ProgressReportResponse.AssigneeRow](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L35).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `name` | `String` | — |
| `totalTasks` | `long` | — |
| `doneTasks` | `long` | — |
| `totalPoints` | `long` | — |
| `donePoints` | `long` | — |

## ProgressReportResponse.MilestoneRow

Record — [team.sprintory_backend.report.dto.ProgressReportResponse.MilestoneRow](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L40).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `targetDate` | `LocalDate` | — |
| `status` | `MilestoneStatus` | — |
| `progress` | `MilestoneProgress` | — |

## ProgressReportResponse.PriorityRow

Record — [team.sprintory_backend.report.dto.ProgressReportResponse.PriorityRow](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L30).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `priority` | `TaskPriority` | — |
| `totalTasks` | `long` | — |
| `doneTasks` | `long` | — |
| `totalPoints` | `long` | — |
| `donePoints` | `long` | — |

## ProgressReportResponse.Risks

Record — [team.sprintory_backend.report.dto.ProgressReportResponse.Risks](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L44).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `overdueTasks` | `long` | — |
| `blockedTasks` | `long` | — |
| `scheduleConflicts` | `long` | — |

## ProgressReportResponse.Summary

Record — [team.sprintory_backend.report.dto.ProgressReportResponse.Summary](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L22).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `totalTasks` | `long` | — |
| `doneTasks` | `long` | — |
| `inProgressTasks` | `long` | — |
| `todoTasks` | `long` | — |
| `totalPoints` | `long` | — |
| `donePoints` | `long` | — |
| `inProgressPoints` | `long` | — |
| `todoPoints` | `long` | — |
| `unestimatedTasks` | `long` | — |
| `percentBasis` | `MilestoneProgress.Basis` | — |
| `percentComplete` | `Integer` | — |

## ProgressReportResponse.TrendWeek

Record — [team.sprintory_backend.report.dto.ProgressReportResponse.TrendWeek](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L48).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `start` | `LocalDate` | — |
| `end` | `LocalDate` | — |
| `created` | `long` | — |
| `completed` | `long` | — |

## ProgressReportResponse.TypeRow

Record — [team.sprintory_backend.report.dto.ProgressReportResponse.TypeRow](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L27).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `TaskType` | — |
| `totalTasks` | `long` | — |
| `doneTasks` | `long` | — |
| `totalPoints` | `long` | — |
| `donePoints` | `long` | — |

## ReportTask

Record — [team.sprintory_backend.report.dto.ReportTask](../../../src/main/java/team/sprintory_backend/report/dto/ReportTask.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskId` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `estimate` | `Integer` | — |
| `assigneeId` | `Long` | — |
| `assigneeName` | `String` | — |
| `deleted` | `boolean` | — |
| `assignees` | `java.util.List<team.sprintory_backend.common.dto.UserRef>` | — |

Constructor handling: [line 10](../../../src/main/java/team/sprintory_backend/report/dto/ReportTask.java#L10).

## SprintReportResponse

Record — [team.sprintory_backend.report.dto.SprintReportResponse](../../../src/main/java/team/sprintory_backend/report/dto/SprintReportResponse.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprint` | `Header` | — |
| `live` | `boolean` | — |
| `today` | `LocalDate` | — |
| `committed` | `Amount` | — |
| `added` | `Amount` | — |
| `removed` | `Amount` | — |
| `completed` | `Amount` | — |
| `carriedOver` | `Amount` | — |
| `notDone` | `Amount` | — |
| `completionPercent` | `Percent` | — |
| `unestimatedTasks` | `long` | — |
| `tasks` | `TaskLists` | — |

## SprintReportResponse.Amount

Record — [team.sprintory_backend.report.dto.SprintReportResponse.Amount](../../../src/main/java/team/sprintory_backend/report/dto/SprintReportResponse.java#L26).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `tasks` | `long` | — |
| `points` | `long` | — |

## SprintReportResponse.Header

Record — [team.sprintory_backend.report.dto.SprintReportResponse.Header](../../../src/main/java/team/sprintory_backend/report/dto/SprintReportResponse.java#L20).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `projectId` | `Long` | — |
| `name` | `String` | — |
| `status` | `SprintStatus` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `endedOn` | `LocalDate` | — |
| `goal` | `String` | — |
| `goalAchieved` | `SprintGoalAchieved` | — |
| `goalNote` | `String` | — |
| `cancelReason` | `String` | — |

## SprintReportResponse.Item

Record — [team.sprintory_backend.report.dto.SprintReportResponse.Item](../../../src/main/java/team/sprintory_backend/report/dto/SprintReportResponse.java#L39).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskId` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `points` | `Integer` | — |
| `assignee` | `UserRef` | — |
| `deleted` | `boolean` | — |
| `assignees` | `List<UserRef>` | — |

Constructor handling: [line 41](../../../src/main/java/team/sprintory_backend/report/dto/SprintReportResponse.java#L41).

## SprintReportResponse.Percent

Record — [team.sprintory_backend.report.dto.SprintReportResponse.Percent](../../../src/main/java/team/sprintory_backend/report/dto/SprintReportResponse.java#L30).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `tasks` | `Integer` | — |
| `points` | `Integer` | — |

## SprintReportResponse.TaskLists

Record — [team.sprintory_backend.report.dto.SprintReportResponse.TaskLists](../../../src/main/java/team/sprintory_backend/report/dto/SprintReportResponse.java#L34).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `completed` | `List<Item>` | — |
| `carriedOver` | `List<Item>` | — |
| `removed` | `List<Item>` | — |
| `addedAfterStart` | `List<Item>` | — |
| `notDone` | `List<Item>` | — |

## SprintTaskRow

Record — [team.sprintory_backend.report.dto.SprintTaskRow](../../../src/main/java/team/sprintory_backend/report/dto/SprintTaskRow.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskId` | `Long` | — |
| `estimate` | `Integer` | — |
| `category` | `BoardColumnCategory` | — |

## WorkloadHistoryResponse

Record — [team.sprintory_backend.report.dto.WorkloadHistoryResponse](../../../src/main/java/team/sprintory_backend/report/dto/WorkloadHistoryResponse.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `scope` | `AllocationScope` | — |
| `today` | `LocalDate` | — |
| `from` | `LocalDate` | — |
| `to` | `LocalDate` | — |
| `overallocatedPeople` | `Integer` | — |
| `people` | `List<Person>` | — |

## WorkloadHistoryResponse.Highest

Record — [team.sprintory_backend.report.dto.WorkloadHistoryResponse.Highest](../../../src/main/java/team/sprintory_backend/report/dto/WorkloadHistoryResponse.java#L22).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `total` | `int` | — |
| `start` | `LocalDate` | — |
| `end` | `LocalDate` | — |
| `peakDates` | `List<LocalDate>` | — |

## WorkloadHistoryResponse.Person

Record — [team.sprintory_backend.report.dto.WorkloadHistoryResponse.Person](../../../src/main/java/team/sprintory_backend/report/dto/WorkloadHistoryResponse.java#L17).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `name` | `String` | — |
| `currentMember` | `boolean` | — |
| `weeks` | `List<Bucket>` | — |
| `overallocatedWeeks` | `int` | — |
| `averageWeekly` | `int` | — |
| `highest` | `Highest` | — |
