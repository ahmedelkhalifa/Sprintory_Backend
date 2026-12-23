# Jira import — REST reference

5 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/projects/{projectId}/jira-format-repair/preview` | [Preview the repair of imported texts (Project Manager)](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/jira-format-repair` | [Run the repair of imported texts (Project Manager)](#operation-2) | 200 |
| GET | `/api/v1/projects/{projectId}/jira-import/mappings` | [List which Jira issue became which task (Project Manager)](#operation-3) | 200 |
| POST | `/api/v1/projects/{projectId}/jira-import/preview` | [Preview a Jira import without saving anything (Project Manager)](#operation-4) | 200 |
| POST | `/api/v1/projects/{projectId}/jira-import` | [Run a Jira import (Project Manager)](#operation-5) | 201 |

## Operation 1

**POST `/api/v1/projects/{projectId}/jira-format-repair/preview`** — Preview the repair of imported texts (Project Manager).

Handler: [JiraFormatRepairController.preview](../../../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraFormatRepairController.java#L21). Return declaration: `JiraFormatRepairService.Report` — [JiraFormatRepairService.Report](../../../src/main/java/team/sprintory_backend/jiraimport/services/JiraFormatRepairService.java#L36). Success status: 200 (explicit code/annotation, or default response for plain DTO).

Mapping conditions: `@PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`.

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `csv` | `MultipartFile` `@RequestParam("csv")` |

Direct domain delegate(s): [JiraFormatRepairService.preview](../../../src/main/java/team/sprintory_backend/jiraimport/services/JiraFormatRepairService.java#L52).

## Operation 2

**POST `/api/v1/projects/{projectId}/jira-format-repair`** — Run the repair of imported texts (Project Manager).

Handler: [JiraFormatRepairController.execute](../../../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraFormatRepairController.java#L28). Return declaration: `JiraFormatRepairService.Report` — [JiraFormatRepairService.Report](../../../src/main/java/team/sprintory_backend/jiraimport/services/JiraFormatRepairService.java#L36). Success status: 200 (explicit code/annotation, or default response for plain DTO).

Mapping conditions: `@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`.

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `csv` | `MultipartFile` `@RequestParam("csv")` |
| `planToken` | `String` `@RequestParam("planToken")` |
| `confirmation` | `String` `@RequestParam("confirmation")` |

Direct domain delegate(s): [JiraFormatRepairService.execute](../../../src/main/java/team/sprintory_backend/jiraimport/services/JiraFormatRepairService.java#L57).

## Operation 3

**GET `/api/v1/projects/{projectId}/jira-import/mappings`** — List which Jira issue became which task (Project Manager).

Handler: [JiraImportController.mappings](../../../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraImportController.java#L30). Return declaration: `List<JiraIssueMappingResponse>` — [JiraIssueMappingResponse](../../../src/main/java/team/sprintory_backend/jiraimport/dto/JiraIssueMappingResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [JiraImportService.mappings](../../../src/main/java/team/sprintory_backend/jiraimport/services/JiraImportService.java#L78).

## Operation 4

**POST `/api/v1/projects/{projectId}/jira-import/preview`** — Preview a Jira import without saving anything (Project Manager).

Handler: [JiraImportController.preview](../../../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraImportController.java#L37). Return declaration: `JiraImportPreview` — [JiraImportPreview](../../../src/main/java/team/sprintory_backend/jiraimport/dto/JiraImportPreview.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

Mapping conditions: `@PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`.

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `csv` | `MultipartFile` `@RequestParam("csv")` |
| `sprints` | `MultipartFile` `@RequestParam(value = "sprints", required = false)` |

Direct domain delegate(s): [JiraImportService.preview](../../../src/main/java/team/sprintory_backend/jiraimport/services/JiraImportService.java#L70).

## Operation 5

**POST `/api/v1/projects/{projectId}/jira-import`** — Run a Jira import (Project Manager).

Handler: [JiraImportController.execute](../../../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraImportController.java#L49). Return declaration: `ResponseEntity<JiraImportResult>` — [JiraImportResult](../../../src/main/java/team/sprintory_backend/jiraimport/dto/JiraImportResult.java#L5). Success status: 201 (explicit code/annotation, or default response for plain DTO).

Mapping conditions: `@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`.

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `csv` | `MultipartFile` `@RequestParam("csv")` |
| `sprints` | `MultipartFile` `@RequestParam(value = "sprints", required = false)` |
| `userMappings` | `String` `@RequestParam(value = "userMappings", required = false)` |
| `confirmation` | `String` `@RequestParam("confirmation")` |

Direct domain delegate(s): [JiraImportService.execute](../../../src/main/java/team/sprintory_backend/jiraimport/services/JiraImportService.java#L87).
