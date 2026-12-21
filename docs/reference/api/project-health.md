# Project health — REST reference

2 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/health` | [Get a project's health label and signals](#operation-1) | 200 |
| GET | `/api/v1/workspaces/{workspaceId}/projects/health` | [Get the health of several projects at once, for the project cards](#operation-2) | 200 |

## Operation 1

**GET `/api/v1/projects/{projectId}/health`** — Get a project's health label and signals.

Handler: [ProjectHealthController.health](../../../src/main/java/team/sprintory_backend/health/controllers/ProjectHealthController.java#L26). Return declaration: `ProjectHealthResponse` — [ProjectHealthResponse](../../../src/main/java/team/sprintory_backend/health/dto/ProjectHealthResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectHealthService.health](../../../src/main/java/team/sprintory_backend/health/services/ProjectHealthService.java#L60).

## Operation 2

**GET `/api/v1/workspaces/{workspaceId}/projects/health`** — Get the health of several projects at once, for the project cards.

Handler: [ProjectHealthController.batch](../../../src/main/java/team/sprintory_backend/health/controllers/ProjectHealthController.java#L33). Return declaration: `List<ProjectHealthResponse>` — [ProjectHealthResponse](../../../src/main/java/team/sprintory_backend/health/dto/ProjectHealthResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `ids` | `List<Long>` `@RequestParam(required = false)` |

Direct domain delegate(s): [ProjectHealthService.batch](../../../src/main/java/team/sprintory_backend/health/services/ProjectHealthService.java#L72).
