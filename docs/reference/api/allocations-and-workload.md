# Allocations and workload — REST reference

8 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/workload` | [Get the daily or weekly workload (Members see only themselves, Viewers have no access)](#operation-1) | 200 |
| GET | `/api/v1/projects/{projectId}/allocations` | [List allocations (Members see only their own, Viewers have no access)](#operation-2) | 200 |
| POST | `/api/v1/projects/{projectId}/allocations` | [Allocate a person to the project or a task (Project Manager / workspace admin)](#operation-3) | 201 |
| GET | `/api/v1/projects/{projectId}/allocations/load` | [Check a person's load before saving an allocation (Project Manager / workspace admin)](#operation-4) | 200 |
| PUT | `/api/v1/allocations/{allocationId}` | [Change an allocation (Project Manager / workspace admin)](#operation-5) | 200 |
| DELETE | `/api/v1/allocations/{allocationId}` | [Delete an allocation (Project Manager / workspace admin)](#operation-6) | 204 |
| GET | `/api/v1/projects/{projectId}/team-capacity/summary` | [Get the team capacity card of the project overview](#operation-7) | 200 |
| GET | `/api/v1/tasks/{taskId}/allocations` | [List the allocations of a task](#operation-8) | 200 |

## Operation 1

**GET `/api/v1/projects/{projectId}/workload`** — Get the daily or weekly workload (Members see only themselves, Viewers have no access).

Handler: [AllocationController.workload](../../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java#L46). Return declaration: `WorkloadResponse` — [WorkloadResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/WorkloadResponse.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `granularity` | `String` `@RequestParam(required = false)` |
| `from` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `to` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |

Direct domain delegate(s): [WorkloadService.workload](../../../src/main/java/team/sprintory_backend/allocation/services/WorkloadService.java#L69).

## Operation 2

**GET `/api/v1/projects/{projectId}/allocations`** — List allocations (Members see only their own, Viewers have no access).

Handler: [AllocationController.list](../../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java#L57). Return declaration: `AllocationListResponse` — [AllocationListResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationListResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AllocationService.list](../../../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java#L92).

## Operation 3

**POST `/api/v1/projects/{projectId}/allocations`** — Allocate a person to the project or a task (Project Manager / workspace admin).

Handler: [AllocationController.create](../../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java#L65). Return declaration: `ResponseEntity<AllocationSaveResponse>` — [AllocationSaveResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationSaveResponse.java#L6). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `AllocationRequest` — [AllocationRequest](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationRequest.java#L16) `@Valid @RequestBody` |

Direct domain delegate(s): [AllocationService.create](../../../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java#L161).

## Operation 4

**GET `/api/v1/projects/{projectId}/allocations/load`** — Check a person's load before saving an allocation (Project Manager / workspace admin).

Handler: [AllocationController.load](../../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java#L76). Return declaration: `AllocationLoadResponse` — [AllocationLoadResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationLoadResponse.java#L12). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `userId` | `Long` `@RequestParam(required = false)` |
| `startDate` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `endDate` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `percent` | `Integer` `@RequestParam(required = false)` |
| `taskId` | `Long` `@RequestParam(required = false)` |
| `excludeAllocationId` | `Long` `@RequestParam(required = false)` |

Direct domain delegate(s): [AllocationService.load](../../../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java#L269).

## Operation 5

**PUT `/api/v1/allocations/{allocationId}`** — Change an allocation (Project Manager / workspace admin).

Handler: [AllocationController.update](../../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java#L91). Return declaration: `AllocationSaveResponse` — [AllocationSaveResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationSaveResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `allocationId` | `Long` `@PathVariable` |
| `request` | `AllocationUpdateRequest` — [AllocationUpdateRequest](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationUpdateRequest.java#L15) `@Valid @RequestBody` |

Direct domain delegate(s): [AllocationService.update](../../../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java#L193).

## Operation 6

**DELETE `/api/v1/allocations/{allocationId}`** — Delete an allocation (Project Manager / workspace admin).

Handler: [AllocationController.delete](../../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java#L100). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `allocationId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AllocationService.delete](../../../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java#L239).

## Operation 7

**GET `/api/v1/projects/{projectId}/team-capacity/summary`** — Get the team capacity card of the project overview.

Handler: [AllocationController.summary](../../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java#L109). Return declaration: `TeamCapacitySummaryResponse` — [TeamCapacitySummaryResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/TeamCapacitySummaryResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AllocationService.summary](../../../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java#L134).

## Operation 8

**GET `/api/v1/tasks/{taskId}/allocations`** — List the allocations of a task.

Handler: [AllocationController.listForTask](../../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java#L117). Return declaration: `TaskAllocationsResponse` — [TaskAllocationsResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/TaskAllocationsResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AllocationService.listForTask](../../../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java#L115).
