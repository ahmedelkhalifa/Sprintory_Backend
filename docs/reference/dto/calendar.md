# calendar — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## CalendarFeedCreatedResponse

Record — [team.sprintory_backend.calendar.dto.CalendarFeedCreatedResponse](../../../src/main/java/team/sprintory_backend/calendar/dto/CalendarFeedCreatedResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `url` | `String` | — |
| `createdAt` | `Instant` | — |

## CalendarFeedsResponse

Record — [team.sprintory_backend.calendar.dto.CalendarFeedsResponse](../../../src/main/java/team/sprintory_backend/calendar/dto/CalendarFeedsResponse.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `personal` | `Personal` | — |
| `projects` | `List<ProjectFeed>` | — |

## CalendarFeedsResponse.Personal

Record — [team.sprintory_backend.calendar.dto.CalendarFeedsResponse.Personal](../../../src/main/java/team/sprintory_backend/calendar/dto/CalendarFeedsResponse.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `createdAt` | `Instant` | — |

## CalendarFeedsResponse.ProjectFeed

Record — [team.sprintory_backend.calendar.dto.CalendarFeedsResponse.ProjectFeed](../../../src/main/java/team/sprintory_backend/calendar/dto/CalendarFeedsResponse.java#L17).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `projectName` | `String` | — |
| `projectKey` | `String` | — |
| `createdAt` | `Instant` | — |
