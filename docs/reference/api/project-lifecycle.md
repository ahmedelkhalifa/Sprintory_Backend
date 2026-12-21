# Project lifecycle — REST reference

11 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/projects/{projectId}/complete` | [Complete a project (Project Manager / workspace admin)](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/archive` | [Archive a project (Project Manager / workspace admin)](#operation-2) | 200 |
| POST | `/api/v1/projects/{projectId}/restore` | [Restore an archived project (Project Manager / workspace admin)](#operation-3) | 200 |
| POST | `/api/v1/projects/{projectId}/reopen` | [Reopen a completed project (Project Manager / workspace admin)](#operation-4) | 200 |
| GET | `/api/v1/projects/{projectId}/closure-summary` | [Get the latest closure summary](#operation-5) | 200 |
| GET | `/api/v1/projects/{projectId}/closure-summaries` | [List the ids of all closure summaries](#operation-6) | 200 |
| GET | `/api/v1/projects/{projectId}/closure-summaries/{summaryId}` | [Get one closure summary](#operation-7) | 200 |
| POST | `/api/v1/projects/{projectId}/handover-exports` | [Request a handover export (Project Manager, or a workspace admin who is in the project)](#operation-8) | 202 |
| GET | `/api/v1/projects/{projectId}/handover-exports` | [List the recent handover exports (Project Manager, or a workspace admin who is in the project)](#operation-9) | 200 |
| GET | `/api/v1/projects/{projectId}/handover-exports/{jobId}` | [Check the status of a handover export (Project Manager, or a workspace admin who is in the project)](#operation-10) | 200 |
| GET | `/api/v1/projects/{projectId}/handover-exports/{jobId}/download` | [Download a finished handover export as a ZIP file (Project Manager, or a workspace admin who is in the project)](#operation-11) | 200 |

## Operation 1

**POST `/api/v1/projects/{projectId}/complete`** — Complete a project (Project Manager / workspace admin).

Handler: [ProjectLifecycleController.complete](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectLifecycleController.java#L22). Return declaration: `ProjectResponse` — [ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `CompleteProjectRequest` — [CompleteProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/CompleteProjectRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectLifecycleService.complete](../../../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java#L51).

## Operation 2

**POST `/api/v1/projects/{projectId}/archive`** — Archive a project (Project Manager / workspace admin).

Handler: [ProjectLifecycleController.archive](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectLifecycleController.java#L28). Return declaration: `ProjectResponse` — [ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `ArchiveProjectRequest` — [ArchiveProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/ArchiveProjectRequest.java#L5) `@Valid @RequestBody(required = false)` |

Direct domain delegate(s): [ProjectLifecycleService.archive](../../../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java#L72).

## Operation 3

**POST `/api/v1/projects/{projectId}/restore`** — Restore an archived project (Project Manager / workspace admin).

Handler: [ProjectLifecycleController.restore](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectLifecycleController.java#L34). Return declaration: `ProjectResponse` — [ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectLifecycleService.restore](../../../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java#L87).

## Operation 4

**POST `/api/v1/projects/{projectId}/reopen`** — Reopen a completed project (Project Manager / workspace admin).

Handler: [ProjectLifecycleController.reopen](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectLifecycleController.java#L39). Return declaration: `ProjectResponse` — [ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectLifecycleService.reopen](../../../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java#L102).

## Operation 5

**GET `/api/v1/projects/{projectId}/closure-summary`** — Get the latest closure summary.

Handler: [ProjectLifecycleController.latest](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectLifecycleController.java#L44). Return declaration: `ProjectClosureSummary.Saved` — [ProjectClosureSummary.Saved](../../../src/main/java/team/sprintory_backend/project/dto/ProjectClosureSummary.java#L22). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectLifecycleService.summary](../../../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java#L125).

## Operation 6

**GET `/api/v1/projects/{projectId}/closure-summaries`** — List the ids of all closure summaries.

Handler: [ProjectLifecycleController.history](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectLifecycleController.java#L49). Return declaration: `List<Long>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectLifecycleService.history](../../../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java#L119).

## Operation 7

**GET `/api/v1/projects/{projectId}/closure-summaries/{summaryId}`** — Get one closure summary.

Handler: [ProjectLifecycleController.summary](../../../src/main/java/team/sprintory_backend/project/controllers/ProjectLifecycleController.java#L54). Return declaration: `ProjectClosureSummary.Saved` — [ProjectClosureSummary.Saved](../../../src/main/java/team/sprintory_backend/project/dto/ProjectClosureSummary.java#L22). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `summaryId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectLifecycleService.summary](../../../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java#L125).

## Operation 8

**POST `/api/v1/projects/{projectId}/handover-exports`** — Request a handover export (Project Manager, or a workspace admin who is in the project).

Handler: [HandoverController.request](../../../src/main/java/team/sprintory_backend/project/handover/HandoverController.java#L28). Return declaration: `ResponseEntity<HandoverResponse>` — [HandoverResponse](../../../src/main/java/team/sprintory_backend/project/handover/HandoverResponse.java#L6). Success status: 202 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [HandoverService.request](../../../src/main/java/team/sprintory_backend/project/handover/HandoverService.java#L44).

## Operation 9

**GET `/api/v1/projects/{projectId}/handover-exports`** — List the recent handover exports (Project Manager, or a workspace admin who is in the project).

Handler: [HandoverController.list](../../../src/main/java/team/sprintory_backend/project/handover/HandoverController.java#L33). Return declaration: `List<HandoverResponse>` — [HandoverResponse](../../../src/main/java/team/sprintory_backend/project/handover/HandoverResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [HandoverService.list](../../../src/main/java/team/sprintory_backend/project/handover/HandoverService.java#L59).

## Operation 10

**GET `/api/v1/projects/{projectId}/handover-exports/{jobId}`** — Check the status of a handover export (Project Manager, or a workspace admin who is in the project).

Handler: [HandoverController.get](../../../src/main/java/team/sprintory_backend/project/handover/HandoverController.java#L37). Return declaration: `HandoverResponse` — [HandoverResponse](../../../src/main/java/team/sprintory_backend/project/handover/HandoverResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `jobId` | `UUID` `@PathVariable` |

Direct domain delegate(s): [HandoverService.get](../../../src/main/java/team/sprintory_backend/project/handover/HandoverService.java#L65).

## Operation 11

**GET `/api/v1/projects/{projectId}/handover-exports/{jobId}/download`** — Download a finished handover export as a ZIP file (Project Manager, or a workspace admin who is in the project).

Handler: [HandoverController.download](../../../src/main/java/team/sprintory_backend/project/handover/HandoverController.java#L41). Return declaration: `ResponseEntity<Resource>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `jobId` | `UUID` `@PathVariable` |

Direct domain delegate(s): [HandoverService.download](../../../src/main/java/team/sprintory_backend/project/handover/HandoverService.java#L72).
