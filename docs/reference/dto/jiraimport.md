# jiraimport — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## JiraImportPreview

Record — [team.sprintory_backend.jiraimport.dto.JiraImportPreview](../../../src/main/java/team/sprintory_backend/jiraimport/dto/JiraImportPreview.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `jiraProjectKey` | `String` | — |
| `sourceIssues` | `int` | — |
| `epicsSkipped` | `int` | — |
| `orphanSubtasksSkipped` | `int` | — |
| `alreadyImported` | `int` | — |
| `newTopLevelItems` | `int` | — |
| `newSubtasks` | `int` | — |
| `newSprints` | `int` | — |
| `assignees` | `List<JiraAssignee>` | — |
| `warnings` | `List<String>` | — |
| `blockers` | `List<String>` | — |
| `ready` | `boolean` | — |

## JiraImportPreview.JiraAssignee

Record — [team.sprintory_backend.jiraimport.dto.JiraImportPreview.JiraAssignee](../../../src/main/java/team/sprintory_backend/jiraimport/dto/JiraImportPreview.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `jiraAccountId` | `String` | — |
| `displayName` | `String` | — |
| `issueCount` | `int` | — |

## JiraImportResult

Record — [team.sprintory_backend.jiraimport.dto.JiraImportResult](../../../src/main/java/team/sprintory_backend/jiraimport/dto/JiraImportResult.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `createdTopLevel` | `int` | — |
| `createdSubtasks` | `int` | — |
| `createdSprints` | `int` | — |
| `skippedExisting` | `int` | — |
| `skippedEpics` | `int` | — |
| `skippedOrphanSubtasks` | `int` | — |
| `commentsImported` | `int` | — |
| `warnings` | `List<String>` | — |

## JiraIssueMappingResponse

Record — [team.sprintory_backend.jiraimport.dto.JiraIssueMappingResponse](../../../src/main/java/team/sprintory_backend/jiraimport/dto/JiraIssueMappingResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `jiraKey` | `String` | — |
| `sprintoryTaskId` | `Long` | — |
| `sprintoryKey` | `String` | — |
| `jiraEpicKey` | `String` | — |

## JiraFormatRepairService.Report

Record — [team.sprintory_backend.jiraimport.services.JiraFormatRepairService.Report](../../../src/main/java/team/sprintory_backend/jiraimport/services/JiraFormatRepairService.java#L36).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `planToken` | `String` | — |
| `eligible` | `int` | — |
| `updated` | `int` | — |
| `findings` | `List<Finding>` | — |
