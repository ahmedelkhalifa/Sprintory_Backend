# Project charter — REST reference

10 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/charter` | [Get the charter: goals, scope and stakeholders](#operation-1) | 200 |
| GET | `/api/v1/projects/{projectId}/charter/history` | [List the changes of the charter, newest first](#operation-2) | 200 |
| POST | `/api/v1/projects/{projectId}/charter/goals` | [Add a goal (Project Manager / Product Owner)](#operation-3) | 201 |
| PUT | `/api/v1/projects/{projectId}/charter/goals/{goalId}` | [Change a goal (Project Manager / Product Owner)](#operation-4) | 200 |
| DELETE | `/api/v1/projects/{projectId}/charter/goals/{goalId}` | [Delete a goal (Project Manager / Product Owner)](#operation-5) | 204 |
| PUT | `/api/v1/projects/{projectId}/charter/goals/order` | [Reorder the goals (Project Manager / Product Owner)](#operation-6) | 200 |
| PUT | `/api/v1/projects/{projectId}/charter/scope` | [Replace the scope (Project Manager / Product Owner)](#operation-7) | 200 |
| POST | `/api/v1/projects/{projectId}/charter/stakeholders` | [Add a stakeholder (Project Manager / Product Owner)](#operation-8) | 201 |
| PUT | `/api/v1/projects/{projectId}/charter/stakeholders/{stakeholderId}` | [Change a stakeholder (Project Manager / Product Owner)](#operation-9) | 200 |
| DELETE | `/api/v1/projects/{projectId}/charter/stakeholders/{stakeholderId}` | [Delete a stakeholder (Project Manager / Product Owner)](#operation-10) | 204 |

## Operation 1

**GET `/api/v1/projects/{projectId}/charter`** — Get the charter: goals, scope and stakeholders.

Handler: [ProjectCharterController.get](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L27). Return declaration: `CharterResponse` — [CharterResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectCharterService.get](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L81).

## Operation 2

**GET `/api/v1/projects/{projectId}/charter/history`** — List the changes of the charter, newest first.

Handler: [ProjectCharterController.history](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L33). Return declaration: `PageResponse<CharterHistoryResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [CharterHistoryResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterHistoryResponse.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [ProjectCharterService.history](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L95).

## Operation 3

**POST `/api/v1/projects/{projectId}/charter/goals`** — Add a goal (Project Manager / Product Owner).

Handler: [ProjectCharterController.createGoal](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L40). Return declaration: `ResponseEntity<CharterGoalResponse>` — [CharterGoalResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalResponse.java#L5). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `CharterGoalRequest` — [CharterGoalRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectCharterService.addGoal](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L102).

## Operation 4

**PUT `/api/v1/projects/{projectId}/charter/goals/{goalId}`** — Change a goal (Project Manager / Product Owner).

Handler: [ProjectCharterController.updateGoal](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L48). Return declaration: `CharterGoalResponse` — [CharterGoalResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `goalId` | `Long` `@PathVariable` |
| `request` | `CharterGoalRequest` — [CharterGoalRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectCharterService.updateGoal](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L114).

## Operation 5

**DELETE `/api/v1/projects/{projectId}/charter/goals/{goalId}`** — Delete a goal (Project Manager / Product Owner).

Handler: [ProjectCharterController.deleteGoal](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L56). Return declaration: `void`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `goalId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectCharterService.removeGoal](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L127).

## Operation 6

**PUT `/api/v1/projects/{projectId}/charter/goals/order`** — Reorder the goals (Project Manager / Product Owner).

Handler: [ProjectCharterController.reorder](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L64). Return declaration: `List<CharterGoalResponse>` — [CharterGoalResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `CharterGoalOrderRequest` — [CharterGoalOrderRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalOrderRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectCharterService.reorderGoals](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L141).

## Operation 7

**PUT `/api/v1/projects/{projectId}/charter/scope`** — Replace the scope (Project Manager / Product Owner).

Handler: [ProjectCharterController.scope](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L71). Return declaration: `CharterResponse` — [CharterResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `CharterScopeRequest` — [CharterScopeRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterScopeRequest.java#L4) `@RequestBody` |

Direct domain delegate(s): [ProjectCharterService.replaceScope](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L167).

## Operation 8

**POST `/api/v1/projects/{projectId}/charter/stakeholders`** — Add a stakeholder (Project Manager / Product Owner).

Handler: [ProjectCharterController.createStakeholder](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L78). Return declaration: `ResponseEntity<CharterStakeholderResponse>` — [CharterStakeholderResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterStakeholderResponse.java#L7). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `CharterStakeholderRequest` — [CharterStakeholderRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterStakeholderRequest.java#L8) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectCharterService.addStakeholder](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L193).

## Operation 9

**PUT `/api/v1/projects/{projectId}/charter/stakeholders/{stakeholderId}`** — Change a stakeholder (Project Manager / Product Owner).

Handler: [ProjectCharterController.updateStakeholder](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L87). Return declaration: `CharterStakeholderResponse` — [CharterStakeholderResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterStakeholderResponse.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `stakeholderId` | `Long` `@PathVariable` |
| `request` | `CharterStakeholderRequest` — [CharterStakeholderRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterStakeholderRequest.java#L8) `@Valid @RequestBody` |

Direct domain delegate(s): [ProjectCharterService.updateStakeholder](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L203).

## Operation 10

**DELETE `/api/v1/projects/{projectId}/charter/stakeholders/{stakeholderId}`** — Delete a stakeholder (Project Manager / Product Owner).

Handler: [ProjectCharterController.deleteStakeholder](../../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java#L95). Return declaration: `void`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `stakeholderId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ProjectCharterService.removeStakeholder](../../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java#L212).
