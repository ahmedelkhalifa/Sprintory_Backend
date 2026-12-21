# Time logging — REST reference

7 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/tasks/{taskId}/time-entries` | [Log time on a task (not Viewers)](#operation-1) | 201 |
| PUT | `/api/v1/time-entries/{entryId}` | [Change my time entry](#operation-2) | 200 |
| DELETE | `/api/v1/time-entries/{entryId}` | [Delete my time entry](#operation-3) | 204 |
| GET | `/api/v1/tasks/{taskId}/time-entries` | [List the time entries of a task: mine, or everyone's with scope=all (Project Manager / Product Owner / Scrum Master)](#operation-4) | 200 |
| GET | `/api/v1/tasks/{taskId}/time-entries` | [List the time entries of a task: mine, or everyone's with scope=all (Project Manager / Product Owner / Scrum Master)](#operation-5) | 200 |
| GET | `/api/v1/projects/{projectId}/time-entries` | [Get the time report of a project (Project Manager / Product Owner / Scrum Master see everyone, others only themselves)](#operation-6) | 200 |
| GET | `/api/v1/tasks/{taskId}/time-summary` | [Get the time totals of a task](#operation-7) | 200 |

## Operation 1

**POST `/api/v1/tasks/{taskId}/time-entries`** — Log time on a task (not Viewers).

Handler: [TimeEntryController.create](../../../src/main/java/team/sprintory_backend/timelog/controllers/TimeEntryController.java#L32). Return declaration: `ResponseEntity<TimeEntryResponse>` — [TimeEntryResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeEntryResponse.java#L9). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `taskId` | `Long` `@PathVariable` |
| `request` | `TimeEntryRequest` — [TimeEntryRequest](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeEntryRequest.java#L9) `@RequestBody` |

Direct domain delegate(s): [TimeEntryService.create](../../../src/main/java/team/sprintory_backend/timelog/services/TimeEntryService.java#L44).

## Operation 2

**PUT `/api/v1/time-entries/{entryId}`** — Change my time entry.

Handler: [TimeEntryController.update](../../../src/main/java/team/sprintory_backend/timelog/controllers/TimeEntryController.java#L40). Return declaration: `TimeEntryResponse` — [TimeEntryResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeEntryResponse.java#L9). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `entryId` | `Long` `@PathVariable` |
| `request` | `TimeEntryRequest` — [TimeEntryRequest](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeEntryRequest.java#L9) `@RequestBody` |

Direct domain delegate(s): [TimeEntryService.update](../../../src/main/java/team/sprintory_backend/timelog/services/TimeEntryService.java#L61).

## Operation 3

**DELETE `/api/v1/time-entries/{entryId}`** — Delete my time entry.

Handler: [TimeEntryController.delete](../../../src/main/java/team/sprintory_backend/timelog/controllers/TimeEntryController.java#L47). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `entryId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TimeEntryService.delete](../../../src/main/java/team/sprintory_backend/timelog/services/TimeEntryService.java#L80).

## Operation 4

**GET `/api/v1/tasks/{taskId}/time-entries`** — List the time entries of a task: mine, or everyone's with scope=all (Project Manager / Product Owner / Scrum Master).

Handler: [TimeEntryController.mine](../../../src/main/java/team/sprintory_backend/timelog/controllers/TimeEntryController.java#L54). Return declaration: `List<TimeEntryResponse>` — [TimeEntryResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeEntryResponse.java#L9). Success status: 200 (explicit code/annotation, or default response for plain DTO).

Mapping conditions: `@GetMapping(value = "/tasks/{taskId}/time-entries", params = "scope!=all")`.

| Parameter | Declaration / binding |
| --- | --- |
| `taskId` | `Long` `@PathVariable` |
| `mine` | `boolean` `@RequestParam(defaultValue = "true")` |
| `scope` | `String` `@RequestParam(defaultValue = "mine")` |

Direct domain delegate(s): [TimeEntryService.mine](../../../src/main/java/team/sprintory_backend/timelog/services/TimeEntryService.java#L89).

## Operation 5

**GET `/api/v1/tasks/{taskId}/time-entries`** — List the time entries of a task: mine, or everyone's with scope=all (Project Manager / Product Owner / Scrum Master).

Handler: [TimeEntryController.all](../../../src/main/java/team/sprintory_backend/timelog/controllers/TimeEntryController.java#L63). Return declaration: `TimeReportResponse` — [TimeReportResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeReportResponse.java#L9). Success status: 200 (explicit code/annotation, or default response for plain DTO).

Mapping conditions: `@GetMapping(value = "/tasks/{taskId}/time-entries", params = "scope=all")`.

| Parameter | Declaration / binding |
| --- | --- |
| `taskId` | `Long` `@PathVariable` |
| `page` | `int` `@RequestParam(defaultValue = "0")` |
| `size` | `int` `@RequestParam(defaultValue = "50")` |

Direct domain delegate(s): [TimeReportService.allForTask](../../../src/main/java/team/sprintory_backend/timelog/services/TimeReportService.java#L30).

## Operation 6

**GET `/api/v1/projects/{projectId}/time-entries`** — Get the time report of a project (Project Manager / Product Owner / Scrum Master see everyone, others only themselves).

Handler: [TimeEntryController.project](../../../src/main/java/team/sprintory_backend/timelog/controllers/TimeEntryController.java#L70). Return declaration: `TimeReportResponse` — [TimeReportResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeReportResponse.java#L9). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `userId` | `Long` `@RequestParam(required = false)` |
| `taskId` | `Long` `@RequestParam(required = false)` |
| `sprintId` | `Long` `@RequestParam(required = false)` |
| `milestoneId` | `Long` `@RequestParam(required = false)` |
| `q` | `String` `@RequestParam(required = false)` |
| `from` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `to` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `page` | `int` `@RequestParam(defaultValue = "0")` |
| `size` | `int` `@RequestParam(defaultValue = "50")` |

Direct domain delegate(s): [TimeReportService.forProject](../../../src/main/java/team/sprintory_backend/timelog/services/TimeReportService.java#L40).

## Operation 7

**GET `/api/v1/tasks/{taskId}/time-summary`** — Get the time totals of a task.

Handler: [TimeEntryController.summary](../../../src/main/java/team/sprintory_backend/timelog/controllers/TimeEntryController.java#L83). Return declaration: `TimeSummaryResponse` — [TimeSummaryResponse](../../../src/main/java/team/sprintory_backend/timelog/dto/TimeSummaryResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TimeEntryService.summary](../../../src/main/java/team/sprintory_backend/timelog/services/TimeEntryService.java#L97).
