# Reports — REST reference

5 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/reports/progress` | [Get the progress report of a project](#operation-1) | 200 |
| GET | `/api/v1/sprints/{sprintId}/report` | [Get the report of a sprint](#operation-2) | 200 |
| GET | `/api/v1/projects/{projectId}/reports/workload-history` | [Get the workload history (Members see only themselves, Viewers have no access)](#operation-3) | 200 |
| GET | `/api/v1/projects/{projectId}/reports/{report}/export` | [Export a report of a project as PDF or CSV](#operation-4) | 200 |
| GET | `/api/v1/sprints/{sprintId}/report/export` | [Export the report of a sprint as PDF or CSV](#operation-5) | 200 |

## Operation 1

**GET `/api/v1/projects/{projectId}/reports/progress`** — Get the progress report of a project.

Handler: [ReportController.progress](../../../src/main/java/team/sprintory_backend/report/controllers/ReportController.java#L33). Return declaration: `ProgressReportResponse` — [ProgressReportResponse](../../../src/main/java/team/sprintory_backend/report/dto/ProgressReportResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `from` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `to` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `sprintId` | `Long` `@RequestParam(required = false)` |
| `milestoneId` | `Long` `@RequestParam(required = false)` |

Direct domain delegate(s): [ProgressReportService.progress](../../../src/main/java/team/sprintory_backend/report/services/ProgressReportService.java#L44).

## Operation 2

**GET `/api/v1/sprints/{sprintId}/report`** — Get the report of a sprint.

Handler: [ReportController.sprint](../../../src/main/java/team/sprintory_backend/report/controllers/ReportController.java#L44). Return declaration: `SprintReportResponse` — [SprintReportResponse](../../../src/main/java/team/sprintory_backend/report/dto/SprintReportResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SprintReportService.report](../../../src/main/java/team/sprintory_backend/report/services/SprintReportService.java#L49).

## Operation 3

**GET `/api/v1/projects/{projectId}/reports/workload-history`** — Get the workload history (Members see only themselves, Viewers have no access).

Handler: [ReportController.workloadHistory](../../../src/main/java/team/sprintory_backend/report/controllers/ReportController.java#L50). Return declaration: `WorkloadHistoryResponse` — [WorkloadHistoryResponse](../../../src/main/java/team/sprintory_backend/report/dto/WorkloadHistoryResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `from` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |
| `to` | `LocalDate` `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` |

Direct domain delegate(s): [WorkloadHistoryService.history](../../../src/main/java/team/sprintory_backend/report/services/WorkloadHistoryService.java#L50).

## Operation 4

**GET `/api/v1/projects/{projectId}/reports/{report}/export`** — Export a report of a project as PDF or CSV.

Handler: [ReportExportController.project](../../../src/main/java/team/sprintory_backend/report/controllers/ReportExportController.java#L31). Return declaration: `ResponseEntity<byte[]>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `report` | `String` `@Parameter(schema = @Schema(allowableValues = {"progress", "burndown", "velocity", "time", "workload-history"})) @PathVariable` |
| `format` | `String` `@Parameter(schema = @Schema(allowableValues = {"pdf", "csv"})) @RequestParam(required = false)` |
| `filters` | `Map<String, String>` `@Parameter(hidden = true) @RequestParam` |

Direct domain delegate(s): [ReportExportService.project](../../../src/main/java/team/sprintory_backend/report/export/ReportExportService.java#L43).

## Operation 5

**GET `/api/v1/sprints/{sprintId}/report/export`** — Export the report of a sprint as PDF or CSV.

Handler: [ReportExportController.sprint](../../../src/main/java/team/sprintory_backend/report/controllers/ReportExportController.java#L53). Return declaration: `ResponseEntity<byte[]>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |
| `format` | `String` `@Parameter(schema = @Schema(allowableValues = {"pdf", "csv"})) @RequestParam(required = false)` |
| `filters` | `Map<String, String>` `@Parameter(hidden = true) @RequestParam` |

Direct domain delegate(s): [ReportExportService.sprint](../../../src/main/java/team/sprintory_backend/report/export/ReportExportService.java#L47).
