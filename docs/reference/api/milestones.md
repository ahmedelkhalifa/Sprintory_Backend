# Milestones — REST reference

8 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/milestones` | [List milestones with their progress](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/milestones` | [Create a milestone (Project Manager / Product Owner)](#operation-2) | 201 |
| GET | `/api/v1/milestones/{milestoneId}` | [Get a milestone](#operation-3) | 200 |
| PUT | `/api/v1/milestones/{milestoneId}` | [Change a milestone (Project Manager / Product Owner)](#operation-4) | 200 |
| DELETE | `/api/v1/milestones/{milestoneId}` | [Delete a milestone and unlink its tasks (Project Manager / Product Owner)](#operation-5) | 204 |
| POST | `/api/v1/milestones/{milestoneId}/restore` | [Restore a deleted milestone (Project Manager / Product Owner)](#operation-6) | 200 |
| POST | `/api/v1/milestones/{milestoneId}/tasks` | [Link tasks to a milestone (not Viewers)](#operation-7) | 200 |
| PUT | `/api/v1/tasks/{taskId}/milestone` | [Set or clear the milestone of a task (not Viewers)](#operation-8) | 200 |

## Operation 1

**GET `/api/v1/projects/{projectId}/milestones`** — List milestones with their progress.

Handler: [MilestoneController.list](../../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java#L38). Return declaration: `MilestoneListResponse` — [MilestoneListResponse](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneListResponse.java#L9). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [MilestoneService.list](../../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java#L73).

## Operation 2

**POST `/api/v1/projects/{projectId}/milestones`** — Create a milestone (Project Manager / Product Owner).

Handler: [MilestoneController.create](../../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java#L46). Return declaration: `ResponseEntity<MilestoneResponse>` — [MilestoneResponse](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneResponse.java#L14). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `MilestoneRequest` — [MilestoneRequest](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneRequest.java#L14) `@Valid @RequestBody` |

Direct domain delegate(s): [MilestoneService.create](../../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java#L91).

## Operation 3

**GET `/api/v1/milestones/{milestoneId}`** — Get a milestone.

Handler: [MilestoneController.get](../../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java#L57). Return declaration: `MilestoneResponse` — [MilestoneResponse](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `milestoneId` | `Long` `@PathVariable` |

Direct domain delegate(s): [MilestoneService.get](../../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java#L82).

## Operation 4

**PUT `/api/v1/milestones/{milestoneId}`** — Change a milestone (Project Manager / Product Owner).

Handler: [MilestoneController.update](../../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java#L64). Return declaration: `MilestoneResponse` — [MilestoneResponse](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `milestoneId` | `Long` `@PathVariable` |
| `request` | `MilestoneRequest` — [MilestoneRequest](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneRequest.java#L14) `@Valid @RequestBody` |

Direct domain delegate(s): [MilestoneService.update](../../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java#L115).

## Operation 5

**DELETE `/api/v1/milestones/{milestoneId}`** — Delete a milestone and unlink its tasks (Project Manager / Product Owner).

Handler: [MilestoneController.delete](../../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java#L73). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `milestoneId` | `Long` `@PathVariable` |

Direct domain delegate(s): [MilestoneService.delete](../../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java#L151).

## Operation 6

**POST `/api/v1/milestones/{milestoneId}/restore`** — Restore a deleted milestone (Project Manager / Product Owner).

Handler: [MilestoneController.restore](../../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java#L82). Return declaration: `MilestoneResponse` — [MilestoneResponse](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `milestoneId` | `Long` `@PathVariable` |

Direct domain delegate(s): [MilestoneService.restore](../../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java#L170).

## Operation 7

**POST `/api/v1/milestones/{milestoneId}/tasks`** — Link tasks to a milestone (not Viewers).

Handler: [MilestoneController.linkTasks](../../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java#L90). Return declaration: `MilestoneResponse` — [MilestoneResponse](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `milestoneId` | `Long` `@PathVariable` |
| `request` | `MilestoneTasksRequest` — [MilestoneTasksRequest](../../../src/main/java/team/sprintory_backend/milestone/dto/MilestoneTasksRequest.java#L9) `@Valid @RequestBody` |

Direct domain delegate(s): [MilestoneService.linkTasks](../../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java#L194).

## Operation 8

**PUT `/api/v1/tasks/{taskId}/milestone`** — Set or clear the milestone of a task (not Viewers).

Handler: [MilestoneController.setTaskMilestone](../../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java#L99). Return declaration: `TaskResponse` — [TaskResponse](../../../src/main/java/team/sprintory_backend/task/dto/TaskResponse.java#L18). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `taskId` | `Long` `@PathVariable` |
| `request` | `TaskMilestoneRequest` — [TaskMilestoneRequest](../../../src/main/java/team/sprintory_backend/milestone/dto/TaskMilestoneRequest.java#L4) `@RequestBody` |

Direct domain delegate(s): [MilestoneService.setTaskMilestone](../../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java#L213).
