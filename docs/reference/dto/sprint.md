# sprint — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## ActiveSprintStatus

Record — [team.sprintory_backend.sprint.dto.ActiveSprintStatus](../../../src/main/java/team/sprintory_backend/sprint/dto/ActiveSprintStatus.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `burndownStatus` | `BurndownStatus` | — |

## AvailabilityRequest

Record — [team.sprintory_backend.sprint.dto.AvailabilityRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/AvailabilityRequest.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `availableDays` | `Integer` | `@NotNull @Min(0)` |

## BurndownResponse

Record — [team.sprintory_backend.sprint.dto.BurndownResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/BurndownResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprintId` | `Long` | — |
| `sprintName` | `String` | — |
| `sprintStatus` | `SprintStatus` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `endedOn` | `LocalDate` | — |
| `today` | `LocalDate` | — |
| `unit` | `BurndownUnit` | — |
| `days` | `BurndownDays` | — |
| `hasDailyData` | `boolean` | — |
| `dates` | `List<LocalDate>` | — |
| `ideal` | `List<Double>` | — |
| `actual` | `List<Long>` | — |
| `scopeChanges` | `List<Long>` | — |
| `summary` | `Summary` | — |
| `status` | `BurndownStatus` | — |

## BurndownResponse.Summary

Record — [team.sprintory_backend.sprint.dto.BurndownResponse.Summary](../../../src/main/java/team/sprintory_backend/sprint/dto/BurndownResponse.java#L18).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `committed` | `Long` | — |
| `currentScope` | `Long` | — |
| `scopeChange` | `Long` | — |
| `done` | `Long` | — |
| `remaining` | `Long` | — |
| `daysLeft` | `int` | — |
| `unestimatedTasks` | `Long` | — |

## CancelSprintRequest

Record — [team.sprintory_backend.sprint.dto.CancelSprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/CancelSprintRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `reason` | `String` | `@NotBlank @Size(max = 1000)` |

## CapacitySuggestionResponse

Record — [team.sprintory_backend.sprint.dto.CapacitySuggestionResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/CapacitySuggestionResponse.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `suggestedCapacity` | `Integer` | — |
| `averageVelocity` | `Double` | — |
| `normalPersonDays` | `int` | — |
| `availablePersonDays` | `int` | — |
| `workingDays` | `int` | — |
| `members` | `List<MemberAvailability>` | — |

## CapacitySuggestionResponse.MemberAvailability

Record — [team.sprintory_backend.sprint.dto.CapacitySuggestionResponse.MemberAvailability](../../../src/main/java/team/sprintory_backend/sprint/dto/CapacitySuggestionResponse.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `availableDays` | `int` | — |

## CloseSprintPreviewResponse

Record — [team.sprintory_backend.sprint.dto.CloseSprintPreviewResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/CloseSprintPreviewResponse.java#L15).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprintId` | `Long` | — |
| `name` | `String` | — |
| `endDate` | `LocalDate` | — |
| `doneCount` | `int` | — |
| `donePoints` | `int` | — |
| `unfinishedCount` | `int` | — |
| `unfinishedPoints` | `int` | — |
| `unfinished` | `List<UnfinishedItem>` | — |
| `endsEarly` | `boolean` | — |
| `daysLeft` | `int` | — |
| `plannedSprints` | `List<PlannedSprint>` | — |

## CloseSprintPreviewResponse.PlannedSprint

Record — [team.sprintory_backend.sprint.dto.CloseSprintPreviewResponse.PlannedSprint](../../../src/main/java/team/sprintory_backend/sprint/dto/CloseSprintPreviewResponse.java#L26).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `startDate` | `LocalDate` | — |

## CloseSprintPreviewResponse.UnfinishedItem

Record — [team.sprintory_backend.sprint.dto.CloseSprintPreviewResponse.UnfinishedItem](../../../src/main/java/team/sprintory_backend/sprint/dto/CloseSprintPreviewResponse.java#L23).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskId` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `estimate` | `Integer` | — |
| `statusName` | `String` | — |
| `openSubtasks` | `int` | — |

## CompleteSprintRequest

Record — [team.sprintory_backend.sprint.dto.CompleteSprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/CompleteSprintRequest.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `carryOverSprintId` | `Long` | — |
| `createSprint` | `Boolean` | — |
| `goalAchieved` | `SprintGoalAchieved` | `@NotNull` |
| `goalNote` | `String` | `@Size(max = 1000)` |
| `confirmEarlyClose` | `Boolean` | — |

Constructor handling: [line 19](../../../src/main/java/team/sprintory_backend/sprint/dto/CompleteSprintRequest.java#L19).

## CompleteSprintResponse

Record — [team.sprintory_backend.sprint.dto.CompleteSprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/CompleteSprintResponse.java#L3).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprint` | `SprintResponse` | — |
| `carriedOver` | `int` | — |
| `toSprint` | `SprintResponse` | — |

## MoveSprintTaskRequest

Record — [team.sprintory_backend.sprint.dto.MoveSprintTaskRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/MoveSprintTaskRequest.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull` |
| `sprintId` | `Long` | — |
| `afterTaskId` | `Long` | — |

## SprintCommitmentResponse

Record — [team.sprintory_backend.sprint.dto.SprintCommitmentResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintCommitmentResponse.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskId` | `Long` | — |
| `taskKey` | `String` | — |
| `committedEstimate` | `Integer` | — |
| `position` | `int` | — |

## SprintLengthRequest

Record — [team.sprintory_backend.sprint.dto.SprintLengthRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintLengthRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `days` | `Integer` | `@NotNull @Min(2) @Max(90)` |

## SprintLengthResponse

Record — [team.sprintory_backend.sprint.dto.SprintLengthResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintLengthResponse.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprintLengthDays` | `int` | — |

## SprintRequest

Record — [team.sprintory_backend.sprint.dto.SprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@Size(max = 100)` |
| `goal` | `String` | `@Size(max = 5000)` |
| `capacity` | `Integer` | `@Min(0)` |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `clearCapacity` | `Boolean` | — |

Constructor handling: [line 15](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintRequest.java#L15).

## SprintResponse

Record — [team.sprintory_backend.sprint.dto.SprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `projectId` | `Long` | — |
| `name` | `String` | — |
| `goal` | `String` | — |
| `capacity` | `Integer` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `status` | `SprintStatus` | — |
| `taskIds` | `List<Long>` | — |
| `completedAt` | `Instant` | — |
| `committedPoints` | `Integer` | — |
| `completedPoints` | `Integer` | — |
| `selectedPoints` | `int` | — |
| `unestimatedTaskIds` | `List<Long>` | — |
| `overCapacity` | `boolean` | — |
| `unfinishedPoints` | `Integer` | — |
| `goalAchieved` | `SprintGoalAchieved` | — |
| `goalNote` | `String` | — |
| `cancelReason` | `String` | — |
| `hasRetro` | `boolean` | — |
| `retroId` | `Long` | — |

## SprintScopeChangeResponse

Record — [team.sprintory_backend.sprint.dto.SprintScopeChangeResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintScopeChangeResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `sprintId` | `Long` | — |
| `taskId` | `Long` | — |
| `taskKey` | `String` | — |
| `action` | `SprintScopeChange.Action` | — |
| `actorId` | `Long` | — |
| `changedAt` | `Instant` | — |

## StartSprintRequest

Record — [team.sprintory_backend.sprint.dto.StartSprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/StartSprintRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `goal` | `String` | `@Size(max = 5000)` |

## VelocityResponse

Record — [team.sprintory_backend.sprint.dto.VelocityResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/VelocityResponse.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprints` | `List<SprintPoints>` | — |
| `averageVelocity` | `Double` | — |
| `averageOf` | `int` | — |

## VelocityResponse.SprintPoints

Record — [team.sprintory_backend.sprint.dto.VelocityResponse.SprintPoints](../../../src/main/java/team/sprintory_backend/sprint/dto/VelocityResponse.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `committedPoints` | `Integer` | — |
| `completedPoints` | `Integer` | — |
| `completedAt` | `Instant` | — |

## BurndownDays

Enum — [team.sprintory_backend.sprint.models.BurndownDays](../../../src/main/java/team/sprintory_backend/sprint/models/BurndownDays.java#L8).

Values: `WORKING`, `CALENDAR`.

## BurndownStatus

Enum — [team.sprintory_backend.sprint.models.BurndownStatus](../../../src/main/java/team/sprintory_backend/sprint/models/BurndownStatus.java#L4).

Values: `ON_TRACK`, `AHEAD`, `BEHIND`.

## BurndownUnit

Enum — [team.sprintory_backend.sprint.models.BurndownUnit](../../../src/main/java/team/sprintory_backend/sprint/models/BurndownUnit.java#L8).

Values: `POINTS`, `TASKS`.

## SprintGoalAchieved

Enum — [team.sprintory_backend.sprint.models.SprintGoalAchieved](../../../src/main/java/team/sprintory_backend/sprint/models/SprintGoalAchieved.java#L4).

Values: `YES`, `PARTIALLY`, `NO`.

## SprintOutcome.Result

Enum — [team.sprintory_backend.sprint.models.SprintOutcome.Result](../../../src/main/java/team/sprintory_backend/sprint/models/SprintOutcome.java#L21).

Values: `DONE`, `CARRIED_OVER`.

## SprintScopeChange.Action

Enum — [team.sprintory_backend.sprint.models.SprintScopeChange.Action](../../../src/main/java/team/sprintory_backend/sprint/models/SprintScopeChange.java#L13).

Values: `ADDED`, `REMOVED`.

## SprintStatus

Enum — [team.sprintory_backend.sprint.models.SprintStatus](../../../src/main/java/team/sprintory_backend/sprint/models/SprintStatus.java#L7).

Values: `PLANNED`, `ACTIVE`, `COMPLETED`, `CANCELLED`.
