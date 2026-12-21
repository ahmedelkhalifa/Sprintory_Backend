# timelog — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## TimeEntryRequest

Record — [team.sprintory_backend.timelog.dto.TimeEntryRequest](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeEntryRequest.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `workDate` | `LocalDate` | — |
| `minutes` | `Integer` | — |
| `note` | `String` | — |

## TimeEntryResponse

Record — [team.sprintory_backend.timelog.dto.TimeEntryResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeEntryResponse.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `taskId` | `Long` | — |
| `workDate` | `LocalDate` | — |
| `minutes` | `int` | — |
| `note` | `String` | — |
| `createdAt` | `Instant` | — |
| `updatedAt` | `Instant` | — |

## TimeReportFilter

Record — [team.sprintory_backend.timelog.dto.TimeReportFilter](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeReportFilter.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `taskId` | `Long` | — |
| `sprintId` | `Long` | — |
| `milestoneId` | `Long` | — |
| `q` | `String` | — |
| `from` | `LocalDate` | — |
| `to` | `LocalDate` | — |
| `page` | `int` | — |
| `size` | `int` | — |

## TimeReportResponse

Record — [team.sprintory_backend.timelog.dto.TimeReportResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeReportResponse.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `entries` | `PageResponse<Entry>` | — |
| `totalMinutes` | `long` | — |
| `byUser` | `List<UserTotal>` | — |
| `byTask` | `List<TaskTotal>` | — |
| `byDay` | `List<DayTotal>` | — |
| `from` | `LocalDate` | — |
| `to` | `LocalDate` | — |
| `canViewAll` | `boolean` | — |

## TimeReportResponse.DayTotal

Record — [team.sprintory_backend.timelog.dto.TimeReportResponse.DayTotal](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeReportResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `workDate` | `LocalDate` | — |
| `totalMinutes` | `long` | — |

## TimeReportResponse.Entry

Record — [team.sprintory_backend.timelog.dto.TimeReportResponse.Entry](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeReportResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `long` | — |
| `taskId` | `long` | — |
| `taskKey` | `String` | — |
| `taskTitle` | `String` | — |
| `user` | `UserRef` | — |
| `workDate` | `LocalDate` | — |
| `minutes` | `int` | — |
| `note` | `String` | — |

## TimeReportResponse.TaskTotal

Record — [team.sprintory_backend.timelog.dto.TimeReportResponse.TaskTotal](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeReportResponse.java#L15).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskId` | `long` | — |
| `taskKey` | `String` | — |
| `taskTitle` | `String` | — |
| `totalMinutes` | `long` | — |

## TimeReportResponse.UserTotal

Record — [team.sprintory_backend.timelog.dto.TimeReportResponse.UserTotal](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeReportResponse.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `user` | `UserRef` | — |
| `totalMinutes` | `long` | — |

## TimeSummaryResponse

Record — [team.sprintory_backend.timelog.dto.TimeSummaryResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeSummaryResponse.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `ownMinutes` | `long` | — |
| `subtasksMinutes` | `long` | — |
| `totalMinutes` | `long` | — |
| `canLog` | `boolean` | — |
| `today` | `LocalDate` | — |
