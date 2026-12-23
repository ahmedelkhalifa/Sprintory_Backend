# Dependencies — REST reference

3 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/tasks/{id}/dependencies` | [Get what blocks a task and what it blocks](#operation-1) | 200 |
| POST | `/api/v1/tasks/{id}/dependencies` | [Add a dependency (not Viewers)](#operation-2) | 201 |
| DELETE | `/api/v1/dependencies/{id}` | [Remove a dependency (not Viewers)](#operation-3) | 204 |

## Operation 1

**GET `/api/v1/tasks/{id}/dependencies`** — Get what blocks a task and what it blocks.

Handler: [DependencyController.get](../../../src/main/java/team/sprintory_backend/dependency/controllers/DependencyController.java#L29). Return declaration: `TaskDependenciesResponse` — [TaskDependenciesResponse](../../../src/main/java/team/sprintory_backend/dependency/dto/TaskDependenciesResponse.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `id` | `Long` `@PathVariable` |

Direct domain delegate(s): [DependencyService.get](../../../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java#L48).

## Operation 2

**POST `/api/v1/tasks/{id}/dependencies`** — Add a dependency (not Viewers).

Handler: [DependencyController.add](../../../src/main/java/team/sprintory_backend/dependency/controllers/DependencyController.java#L34). Return declaration: `DependencyResponse` — [DependencyResponse](../../../src/main/java/team/sprintory_backend/dependency/dto/DependencyResponse.java#L3). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `id` | `Long` `@PathVariable` |
| `request` | `DependencyCreateRequest` — [DependencyCreateRequest](../../../src/main/java/team/sprintory_backend/dependency/dto/DependencyCreateRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [DependencyService.add](../../../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java#L68).

## Operation 3

**DELETE `/api/v1/dependencies/{id}`** — Remove a dependency (not Viewers).

Handler: [DependencyController.remove](../../../src/main/java/team/sprintory_backend/dependency/controllers/DependencyController.java#L40). Return declaration: `void`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `id` | `Long` `@PathVariable` |

Direct domain delegate(s): [DependencyService.remove](../../../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java#L101).
