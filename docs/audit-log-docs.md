# Workspace audit log

The audit log is a workspace-level trail of key domain actions (memberships and roles, settings, sprints, milestones, integration changes, lifecycle, reports, assistant settings and other actions declared in AuditAction). Only workspace admins read the audit log; scope is enforced by AuditLogService; see the controller filters, order and paging. Audit rows store actor/target snapshots and change data, not a mutable reference that requires the original row to survive. No CRUD API for editing audit records.

Use AuditLogService.record within the same transaction as the successful change. Record before/after values only when relevant, never secrets, email bodies, private chats or file content. The enum and its SQL check constraint must be updated together for new actions. Entry history for an individual task is separate. ChangeSource.ASSISTANT is scoped to the real apply thread and marks existing audit/history records, not proposal creation or dry runs.

Most mutable entities extend BaseEntity for created/updated timestamp and actor fields (AuditorProvider returns system when anonymous); append-only event rows use their own timestamps. Check the current model/enum declarations rather than inferring coverage from the product requirements.

## Implementation reference

- REST: [Audit log](reference/api/audit-log.md).
- [audit DTOs and enums](reference/dto/audit.md).
- [AuditLogService](../src/main/java/team/sprintory_backend/audit/services/AuditLogService.java).
- [AuditAction](../src/main/java/team/sprintory_backend/audit/models/AuditAction.java).
- [AuditTarget](../src/main/java/team/sprintory_backend/audit/models/AuditTarget.java).
- [AuditChange](../src/main/java/team/sprintory_backend/audit/models/AuditChange.java).
- [ChangeSource](../src/main/java/team/sprintory_backend/audit/ChangeSource.java).
- [BaseEntity](../src/main/java/team/sprintory_backend/audit/BaseEntity.java).
- [AuditorProvider](../src/main/java/team/sprintory_backend/audit/AuditorProvider.java).
- Related: [task-history-docs](task-history-docs.md), [roles-docs](roles-docs.md), [ai-docs](ai-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
