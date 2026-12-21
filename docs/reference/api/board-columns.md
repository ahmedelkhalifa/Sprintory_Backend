# Board columns — REST reference

5 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/projects/{projectId}/board/columns` | [Add a column to the board (Project Manager / workspace admin)](#operation-1) | 201 |
| PATCH | `/api/v1/projects/{projectId}/board/columns/{columnId}` | [Change a column's name, category or WIP limit (Project Manager / workspace admin)](#operation-2) | 200 |
| PUT | `/api/v1/projects/{projectId}/board/columns/order` | [Reorder the columns (Project Manager / workspace admin)](#operation-3) | 200 |
| DELETE | `/api/v1/projects/{projectId}/board/columns/{columnId}` | [Delete a column, moving its tasks to another one (Project Manager / workspace admin)](#operation-4) | 204 |
| GET | `/api/v1/projects/{projectId}/work-stream` | [Open the board/backlog invalidation stream [VIEW_WORK]](#operation-5) | 200 |

## Operation 1

**POST `/api/v1/projects/{projectId}/board/columns`** — Add a column to the board (Project Manager / workspace admin).

Handler: [ProjectBoardColumnController.add](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectBoardColumnController.java#L24). Return declaration: `ResponseEntity<ProjectBoardResponse>` — [ProjectBoardResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardResponse.java#L11). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `CreateBoardColumnRequest` — [CreateBoardColumnRequest](../../../src/main/java/team/sprintory_backend/project/dto/CreateBoardColumnRequest.java#L9) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectBoardService.add](../../../src/main/java/team/sprintory_backend/project/services/ProjectBoardService.java#L108).

## Operation 2

**PATCH `/api/v1/projects/{projectId}/board/columns/{columnId}`** — Change a column's name, category or WIP limit (Project Manager / workspace admin).

Handler: [ProjectBoardColumnController.update](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectBoardColumnController.java#L33). Return declaration: `ProjectBoardResponse` — [ProjectBoardResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardResponse.java#L11). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `columnId` | `Long` `@PathVariable` |
| `request` | `UpdateBoardColumnRequest` — [UpdateBoardColumnRequest](../../../src/main/java/team/sprintory_backend/project/dto/UpdateBoardColumnRequest.java#L8) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectBoardService.update](../../../src/main/java/team/sprintory_backend/project/services/ProjectBoardService.java#L133).

## Operation 3

**PUT `/api/v1/projects/{projectId}/board/columns/order`** — Reorder the columns (Project Manager / workspace admin).

Handler: [ProjectBoardColumnController.reorder](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectBoardColumnController.java#L41). Return declaration: `ProjectBoardResponse` — [ProjectBoardResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardResponse.java#L11). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `ReorderBoardColumnsRequest` — [ReorderBoardColumnsRequest](../../../src/main/java/team/sprintory_backend/project/dto/ReorderBoardColumnsRequest.java#L9) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectBoardService.reorder](../../../src/main/java/team/sprintory_backend/project/services/ProjectBoardService.java#L178).

## Operation 4

**DELETE `/api/v1/projects/{projectId}/board/columns/{columnId}`** — Delete a column, moving its tasks to another one (Project Manager / workspace admin).

Handler: [ProjectBoardColumnController.delete](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectBoardColumnController.java#L48). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `columnId` | `Long` `@PathVariable` |
| `request` | `DeleteBoardColumnRequest` — [DeleteBoardColumnRequest](../../../src/main/java/team/sprintory_backend/project/dto/DeleteBoardColumnRequest.java#L10) `@Valid @RequestBody(required = false)` |

Direct domain delegate(s): [ProjectBoardService.delete](../../../src/main/java/team/sprintory_backend/project/services/ProjectBoardService.java#L198).

## Operation 5

**GET `/api/v1/projects/{projectId}/work-stream`** — Open the board/backlog invalidation stream [VIEW_WORK].

Handler: [ProjectWorkStreamController.stream](../../../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreamController.java#L27). Return declaration: `SseEmitter`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

Mapping conditions: `@GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)`.

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectWorkStreams.subscribe](../../../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreams.java#L24).
