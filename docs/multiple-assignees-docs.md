# Multiple task assignees

V33 adds the task_assignees relation and migrates existing assignment information. Both parent tasks and subtasks use the shared assignee logic. The canonical multi-assignee fields are assigneeIds in requests and assigneeIds/assignees in responses; existing singular assignment fields remain for compatibility. Use the complete list to update assignments, not repeated calls to the legacy singular field. Validate eligible current project members, deduplicate positive IDs through TaskAssignees. Supply exactly one format: assigneeIds or legacy assigneeId, not both; clearAssignee cannot be combined with either. On PATCH omit all three to keep assignments, use an empty list or clearAssignee to clear.

Assignment changes compare old and new sets, record history and notify newly assigned people. Project/workspace membership removal unassigns departing users. Queries for filters, workload, schedule conflicts, progress reports and integration auto-move must use the shared multi-assignee semantics. When including subtask assignees, the top-level task still appears only once. Do not model children as additional parent WIP or sprint commitments.

## Implementation reference

- REST: [Tasks](reference/api/tasks.md).
- [task DTOs and enums](reference/dto/task.md).
- [TaskAssignees](../src/main/java/team/sprintory_backend/task/services/TaskAssignees.java).
- [TaskApiService](../src/main/java/team/sprintory_backend/task/services/TaskApiService.java).
- [SubtaskService](../src/main/java/team/sprintory_backend/task/services/SubtaskService.java).
- [Task](../src/main/java/team/sprintory_backend/task/models/Task.java).
- Related: [tasks-docs](tasks-docs.md), [notifications-docs](notifications-docs.md), [schedule-docs](schedule-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
