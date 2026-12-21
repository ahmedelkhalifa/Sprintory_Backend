# Audit log — REST reference

2 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/workspaces/{workspaceId}/audit-log` | [List audit log entries, newest first (workspace admin)](#operation-1) | 200 |
| GET | `/api/v1/workspaces/{workspaceId}/audit-log/actors` | [List the people in the audit log, for the filter (workspace admin)](#operation-2) | 200 |

## Operation 1

**GET `/api/v1/workspaces/{workspaceId}/audit-log`** — List audit log entries, newest first (workspace admin).

Handler: [AuditLogController.list](../../../src/main/java/team/sprintory_backend/audit/controllers/AuditLogController.java#L38). Return declaration: `PageResponse<AuditLogEntryResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [AuditLogEntryResponse](../../../src/main/java/team/sprintory_backend/audit/dto/AuditLogEntryResponse.java#L15). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `from` | `String` `@RequestParam(required = false)` |
| `to` | `String` `@RequestParam(required = false)` |
| `actorId` | `Long` `@RequestParam(required = false)` |
| `projectId` | `Long` `@RequestParam(required = false)` |
| `actions` | `String` `@RequestParam(required = false)` |
| `areas` | `String` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [AuditLogService.list](../../../src/main/java/team/sprintory_backend/audit/services/AuditLogService.java#L55).

## Operation 2

**GET `/api/v1/workspaces/{workspaceId}/audit-log/actors`** — List the people in the audit log, for the filter (workspace admin).

Handler: [AuditLogController.actors](../../../src/main/java/team/sprintory_backend/audit/controllers/AuditLogController.java#L54). Return declaration: `List<AuditActorResponse>` — [AuditActorResponse](../../../src/main/java/team/sprintory_backend/audit/dto/AuditActorResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AuditLogService.actors](../../../src/main/java/team/sprintory_backend/audit/services/AuditLogService.java#L66).
