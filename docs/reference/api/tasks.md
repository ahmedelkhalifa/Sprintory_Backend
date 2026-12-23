# Tasks — REST reference

12 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/projects/{projectId}/tasks/{parentId}/subtasks` | [Add a subtask (not Viewers)](#operation-1) | 201 |
| GET | `/api/v1/projects/{projectId}/tasks/{parentId}/subtasks` | [List the subtasks of a task](#operation-2) | 200 |
| PATCH | `/api/v1/projects/{projectId}/tasks/{parentId}/subtasks/{subtaskId}` | [Change a subtask (not Viewers)](#operation-3) | 200 |
| POST | `/api/v1/projects/{projectId}/tasks` | [Create a task (not Viewers)](#operation-4) | 201 |
| GET | `/api/v1/projects/{projectId}/tasks` | [List, search and filter top-level tasks](#operation-5) | 200 |
| GET | `/api/v1/projects/{projectId}/tasks/{taskId}` | [Get a task](#operation-6) | 200 |
| PATCH | `/api/v1/projects/{projectId}/tasks/{taskId}` | [Change a task (not Viewers)](#operation-7) | 200 |
| PUT | `/api/v1/projects/{projectId}/tasks/{taskId}/position` | [Move a task on the board (not Viewers)](#operation-8) | 200 |
| PUT | `/api/v1/projects/{projectId}/tasks/{taskId}/backlog-rank` | [Move a task in the Scrum backlog (Product Owner)](#operation-9) | 200 |
| GET | `/api/v1/projects/{projectId}/tasks/{taskId}/history` | [List the history of a task, newest or oldest first](#operation-10) | 200 |
| POST | `/api/v1/projects/{projectId}/tasks/{taskId}/restore` | [Restore a deleted task (not Viewers)](#operation-11) | 200 |
| DELETE | `/api/v1/projects/{projectId}/tasks/{taskId}` | [Delete a task and its subtasks (not Viewers)](#operation-12) | 204 |

## Operation 1

**POST `/api/v1/projects/{projectId}/tasks/{parentId}/subtasks`** — Add a subtask (not Viewers).

Handler: [SubtaskController.create](../../../src/main/java/team/sprintory_backend/task/controllers/SubtaskController.java#L26). Return declaration: `ResponseEntity<TaskResponse>` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `parentId` | `Long` `@PathVariable` |
| `request` | `CreateSubtaskRequest` — [CreateSubtaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/CreateSubtaskRequest.java#L13) `@Valid @RequestBody` |

Direct domain delegate(s): [SubtaskService.create](../../../src/main/java/team/sprintory_backend/task/services/SubtaskService.java#L45).

## Operation 2

**GET `/api/v1/projects/{projectId}/tasks/{parentId}/subtasks`** — List the subtasks of a task.

Handler: [SubtaskController.list](../../../src/main/java/team/sprintory_backend/task/controllers/SubtaskController.java#L37). Return declaration: `List<TaskResponse>` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `parentId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SubtaskService.list](../../../src/main/java/team/sprintory_backend/task/services/SubtaskService.java#L77).

## Operation 3

**PATCH `/api/v1/projects/{projectId}/tasks/{parentId}/subtasks/{subtaskId}`** — Change a subtask (not Viewers).

Handler: [SubtaskController.update](../../../src/main/java/team/sprintory_backend/task/controllers/SubtaskController.java#L44). Return declaration: `TaskResponse` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `parentId` | `Long` `@PathVariable` |
| `subtaskId` | `Long` `@PathVariable` |
| `request` | `UpdateSubtaskRequest` — [UpdateSubtaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/UpdateSubtaskRequest.java#L14) `@Valid @RequestBody` |

Direct domain delegate(s): [SubtaskService.update](../../../src/main/java/team/sprintory_backend/task/services/SubtaskService.java#L85).

## Operation 4

**POST `/api/v1/projects/{projectId}/tasks`** — Create a task (not Viewers).

Handler: [TaskController.create](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L37). Return declaration: `ResponseEntity<TaskResponse>` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `CreateTaskRequest` — [CreateTaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/CreateTaskRequest.java#L17) `@Valid @RequestBody` |

Direct domain delegate(s): [TaskApiService.create](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L109).

## Operation 5

**GET `/api/v1/projects/{projectId}/tasks`** — List, search and filter top-level tasks.

Handler: [TaskController.list](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L47). Return declaration: `PageResponse<TaskResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `q` | `String` `@RequestParam(required = false)` |
| `type` | `String` `@RequestParam(required = false)` |
| `priority` | `String` `@RequestParam(required = false)` |
| `statusId` | `Long` `@RequestParam(required = false)` |
| `assigneeId` | `Long` `@RequestParam(required = false)` |
| `label` | `String` `@RequestParam(required = false)` |
| `sprintId` | `Long` `@RequestParam(required = false)` |
| `noSprint` | `Boolean` `@RequestParam(required = false)` |
| `blockedOnly` | `Boolean` `@RequestParam(required = false)` |
| `milestoneId` | `Long` `@RequestParam(required = false)` |
| `noMilestone` | `Boolean` `@RequestParam(required = false)` |
| `assigneeIds` | `List<Long>` `@RequestParam(required = false)` |
| `includeSubtaskAssignees` | `Boolean` `@RequestParam(required = false)` |
| `overdueOnly` | `Boolean` `@RequestParam(required = false)` |
| `order` | `String` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [TaskApiService.list](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L161).

## Operation 6

**GET `/api/v1/projects/{projectId}/tasks/{taskId}`** — Get a task.

Handler: [TaskController.get](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L74). Return declaration: `TaskResponse` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TaskApiService.get](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L182).

## Operation 7

**PATCH `/api/v1/projects/{projectId}/tasks/{taskId}`** — Change a task (not Viewers).

Handler: [TaskController.update](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L81). Return declaration: `TaskResponse` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `request` | `UpdateTaskRequest` — [UpdateTaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/UpdateTaskRequest.java#L19) `@Valid @RequestBody` |

Direct domain delegate(s): [TaskApiService.update](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L193).

## Operation 8

**PUT `/api/v1/projects/{projectId}/tasks/{taskId}/position`** — Move a task on the board (not Viewers).

Handler: [TaskController.moveOnBoard](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L94). Return declaration: `TaskResponse` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `request` | `MoveTaskRequest` — [MoveTaskRequest](../../../src/main/java/team/sprintory_backend/task/dto/MoveTaskRequest.java#L10) `@Valid @RequestBody` |

Direct domain delegate(s): [TaskApiService.moveOnBoard](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L382).

## Operation 9

**PUT `/api/v1/projects/{projectId}/tasks/{taskId}/backlog-rank`** — Move a task in the Scrum backlog (Product Owner).

Handler: [TaskController.moveInBacklog](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L103). Return declaration: `TaskResponse` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `request` | `ReorderBacklogRequest` — [ReorderBacklogRequest](../../../src/main/java/team/sprintory_backend/task/dto/ReorderBacklogRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [TaskApiService.moveInBacklog](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L484).

## Operation 10

**GET `/api/v1/projects/{projectId}/tasks/{taskId}/history`** — List the history of a task, newest or oldest first.

Handler: [TaskController.history](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L112). Return declaration: `PageResponse<TaskHistoryEntryResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [TaskHistoryEntryResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskHistoryEntryResponse.java#L11). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `order` | `String` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [TaskApiService.history](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L541).

## Operation 11

**POST `/api/v1/projects/{projectId}/tasks/{taskId}/restore`** — Restore a deleted task (not Viewers).

Handler: [TaskController.restore](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L122). Return declaration: `TaskResponse` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TaskApiService.restore](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L353).

## Operation 12

**DELETE `/api/v1/projects/{projectId}/tasks/{taskId}`** — Delete a task and its subtasks (not Viewers).

Handler: [TaskController.delete](../../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java#L129). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TaskApiService.delete](../../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java#L322).
