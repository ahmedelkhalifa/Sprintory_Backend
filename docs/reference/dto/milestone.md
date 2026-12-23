# milestone — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## MilestoneListResponse

Record — [team.sprintory_backend.milestone.dto.MilestoneListResponse](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneListResponse.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `milestones` | `List<MilestoneResponse>` | — |
| `canManage` | `boolean` | — |
| `canLink` | `boolean` | — |
| `limit` | `int` | — |

## MilestoneProgress

Record — [team.sprintory_backend.milestone.dto.MilestoneProgress](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneProgress.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `totalTasks` | `long` | — |
| `doneTasks` | `long` | — |
| `totalPoints` | `long` | — |
| `donePoints` | `long` | — |
| `basis` | `Basis` | — |
| `percent` | `Integer` | — |

## MilestoneProgress.Basis

Enum — [team.sprintory_backend.milestone.dto.MilestoneProgress.Basis](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneProgress.java#L11).

Values: `POINTS`, `TASKS`.

## MilestoneRequest

Record — [team.sprintory_backend.milestone.dto.MilestoneRequest](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneRequest.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = Milestone.NAME_MAX)` |
| `targetDate` | `LocalDate` | `@NotNull` |
| `description` | `String` | `@Size(max = Milestone.DESCRIPTION_MAX)` |

Constructor handling: [line 19](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneRequest.java#L19).

## MilestoneResponse

Record — [team.sprintory_backend.milestone.dto.MilestoneResponse](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneResponse.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `projectId` | `Long` | — |
| `name` | `String` | — |
| `description` | `String` | — |
| `targetDate` | `LocalDate` | — |
| `status` | `MilestoneStatus` | — |
| `progress` | `MilestoneProgress` | — |
| `createdAt` | `Instant` | — |
| `createdBy` | `UserRef` | — |
| `canManage` | `boolean` | — |
| `canLink` | `boolean` | — |

## MilestoneSummary

Record — [team.sprintory_backend.milestone.dto.MilestoneSummary](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneSummary.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `targetDate` | `LocalDate` | — |

## MilestoneTasksRequest

Record — [team.sprintory_backend.milestone.dto.MilestoneTasksRequest](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneTasksRequest.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskIds` | `List<@NotNull Long>` | `@NotNull @Size(min = 1, max = 100)` |

## TaskMilestoneRequest

Record — [team.sprintory_backend.milestone.dto.TaskMilestoneRequest](../../../src/main/java/team/sprintory_backend/milestone/dto/TaskMilestoneRequest.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `milestoneId` | `Long` | — |

## MilestoneStatus

Enum — [team.sprintory_backend.milestone.models.MilestoneStatus](../../../src/main/java/team/sprintory_backend/milestone/models/MilestoneStatus.java#L9).

Values: `EMPTY`, `UPCOMING`, `OVERDUE`, `REACHED`.
