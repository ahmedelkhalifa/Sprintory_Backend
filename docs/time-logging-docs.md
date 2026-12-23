# Personal time logging

Time entries are persisted per task/subtask, author, day and minutes. The caller with LOG_TIME can create/edit/delete only their own entries. Author is immutable and is not inferred from task assignee. Note is plain text; never copy it to public task history. Non-members, including workspace admins outside the project, are refused. Read scope distinguishes own details from project-wide time-report permissions.

All writes enforce the 1,440-minute daily limit across the caller's workspace, not just the current task. The lock order is project row then transaction-scoped PostgreSQL advisory lock keyed by workspace/user. Read committed lets the sum see preceding writes after waiting. Exclude the entry being edited; soft-deleted entries do not count, but live entries on deleted tasks still consume capacity. Deletion is soft. No client-side timer or import bypasses these checks.

Use create/update/delete with validated request bodies and the task summary endpoint for totals. A refusal with TIME_DAILY_LIMIT_EXCEEDED is not a partial save. Time reports use their own read-only query and permission logic.

## Implementation reference

- REST: [Time logging](reference/api/time-logging.md).
- [timelog DTOs and enums](reference/dto/timelog.md).
- [TimeEntryService](../src/main/java/team/sprintory_backend/timelog/services/TimeEntryService.java).
- [TimeEntryRepository](../src/main/java/team/sprintory_backend/timelog/repositories/TimeEntryRepository.java).
- Related: [time-reporting-docs](time-reporting-docs.md), [tasks-docs](tasks-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
