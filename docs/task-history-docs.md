# Task activity history

Task history is an append-only, task-scoped activity feed, not the workspace audit log. A paginated history request supports newest/oldest order. The service records meaningful status changes, field changes, assignment changes, sprint scope/carry-over, milestone links, dependency changes and other task operations through existing history writers. Preserve actor and before/after snapshots; historical display names/column labels must not depend on a deleted object still existing. GitHub auto-moves can have a nullable actor ID with an explicit actor snapshot.

History is written in the same transaction as the domain mutation. Assistant apply uses the thread-bound ChangeSource marker so history can identify assistant-originated operations. Do not record private time notes, passwords, credential material or arbitrary rich-text payloads in history. Read access is scoped to the task/project; filters do not override it.

Status history is also an input to reports and delay/bottleneck rules. It records historic labels, not a complete versioned board config. A renamed column or a missing prior entry is not proof of continuous historical occupancy. Use the conservative history calculator when interpreting WIP.

## Implementation reference

- REST: [Tasks](reference/api/tasks.md).
- [task DTOs and enums](reference/dto/task.md).
- [TaskStatusHistoryService](../src/main/java/team/sprintory_backend/task/services/TaskStatusHistoryService.java).
- [TaskHistoryEntry](../src/main/java/team/sprintory_backend/task/models/TaskHistoryEntry.java).
- [TaskHistoryType](../src/main/java/team/sprintory_backend/task/models/TaskHistoryType.java).
- Related: [audit-log-docs](audit-log-docs.md), [tasks-docs](tasks-docs.md), [ai-docs](ai-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
