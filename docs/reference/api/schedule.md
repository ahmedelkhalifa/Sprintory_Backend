# Schedule — REST reference

1 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/schedule` | [Get the Gantt chart data of a project](#operation-1) | 200 |

## Operation 1

**GET `/api/v1/projects/{projectId}/schedule`** — Get the Gantt chart data of a project.

Handler: [ScheduleController.get](../../../src/main/java/team/sprintory_backend/schedule/controllers/ScheduleController.java#L29). Return declaration: `ScheduleResponse` — [ScheduleResponse](../../../src/main/java/team/sprintory_backend/schedule/dto/ScheduleResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `assigneeId` | `Long` `@RequestParam(required = false)` |
| `statusId` | `Long` `@RequestParam(required = false)` |
| `statusCategory` | `BoardColumnCategory` — [BoardColumnCategory](../../../src/main/java/team/sprintory_backend/project/models/BoardColumnCategory.java#L4) `@RequestParam(required = false)` |
| `milestoneId` | `Long` `@RequestParam(required = false)` |
| `sprintId` | `Long` `@RequestParam(required = false)` |
| `type` | `TaskType` — [TaskType](../../../src/main/java/team/sprintory_backend/task/models/TaskType.java#L4) `@RequestParam(required = false)` |
| `hideDone` | `Boolean` `@RequestParam(required = false)` |
| `from` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `to` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |

Direct domain delegate(s): [ScheduleService.get](../../../src/main/java/team/sprintory_backend/schedule/services/ScheduleService.java#L41).
