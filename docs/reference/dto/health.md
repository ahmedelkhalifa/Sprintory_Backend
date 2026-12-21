# health — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## ProjectHealthResponse

Record — [team.sprintory_backend.health.dto.ProjectHealthResponse](../../../src/main/java/team/sprintory_backend/health/dto/ProjectHealthResponse.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `lifecycleStatus` | `ProjectLifecycleState` | — |
| `today` | `LocalDate` | — |
| `label` | `Label` | — |
| `reasons` | `List<Reason>` | — |
| `signals` | `Signals` | — |

## ProjectHealthResponse.ActiveSprint

Record — [team.sprintory_backend.health.dto.ProjectHealthResponse.ActiveSprint](../../../src/main/java/team/sprintory_backend/health/dto/ProjectHealthResponse.java#L31).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `burndownStatus` | `BurndownStatus` | — |

## ProjectHealthResponse.Label

Enum — [team.sprintory_backend.health.dto.ProjectHealthResponse.Label](../../../src/main/java/team/sprintory_backend/health/dto/ProjectHealthResponse.java#L17).

Values: `HEALTHY`, `NEEDS_ATTENTION`, `AT_RISK`, `COMPLETED`, `ARCHIVED`.

## ProjectHealthResponse.MilestoneRef

Record — [team.sprintory_backend.health.dto.ProjectHealthResponse.MilestoneRef](../../../src/main/java/team/sprintory_backend/health/dto/ProjectHealthResponse.java#L27).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `targetDate` | `LocalDate` | — |

## ProjectHealthResponse.Reason

Enum — [team.sprintory_backend.health.dto.ProjectHealthResponse.Reason](../../../src/main/java/team/sprintory_backend/health/dto/ProjectHealthResponse.java#L20).

Values: `OVERDUE_MILESTONES`, `SPRINT_BEHIND`, `OVERDUE_TASKS`, `SCHEDULE_CONFLICTS`, `OVERALLOCATED_PEOPLE`.

## ProjectHealthResponse.Signals

Record — [team.sprintory_backend.health.dto.ProjectHealthResponse.Signals](../../../src/main/java/team/sprintory_backend/health/dto/ProjectHealthResponse.java#L23).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `overdueTasks` | `long` | — |
| `scheduleConflicts` | `int` | — |
| `overallocatedPeople` | `Integer` | — |
| `overdueMilestones` | `List<MilestoneRef>` | — |
| `activeSprint` | `ActiveSprint` | — |
