# Tasks, subtasks, ordering and filters

## Core model
The task counter is per project and increments under a project lock; keys never get reused. Task types are TASK, STORY and BUG; status points at a board column; priority is HIGHEST through LOWEST. Top-level tasks hold estimates (points), sprint and milestone; subtasks share the task table, link one level deep, inherit sprint/milestone context and use estimateMinutes. List and board queries exclude children and soft-deleted tasks. Task descriptions are validated rich text; old stored plain text is tolerated.

VIEW_WORK permits reading. EDIT_TASKS permits creation, editing, board movement, soft deletion and restoration; MANAGE_BACKLOG permits ordering the Scrum backlog. Task mutations honor project/workspace read-only state, cross-project scope and assignee eligibility. Create/update can accept multiple assignee IDs; the older singular field is retained for compatibility. See [assignees](multiple-assignees-docs.md) for semantics. Task start and due date are paired; date patches that introduce a conflict require explicit confirmation.

## Updates and moves
PATCH uses nullable fields plus explicit clear flags (do not confuse omitted fields with the request to clear a value). For a move, use the board position endpoint, not a client-calculated stored rank. A move of a blocked task can return BLOCKED_TASK_CONFIRMATION_REQUIRED. Moving a parent to DONE with unfinished children can return OPEN_SUBTASKS_CONFIRMATION_REQUIRED. Date edits can return SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED. Confirm the exact situation using the supported body flags and retry only if the user agrees. All confirmations are rechecked server-side.

A parent's deletion marks its currently live children using deleted_with_parent_id; restoring the parent restores exactly those children, not previously deleted ones. Do not query deleted rows through ordinary JPA; native read/restore paths filter explicitly. Status/field/assignee history and domain events are recorded on real changes. The TaskResponse includes computed riskLevel (where applicable), dependency/blocked information and subtask counts; read these instead of recomputing from UI columns.

## Client filters
List parameters cover text/key, type/priority, status, assignees (optionally include subtask assignees), labels, sprint/milestone (including explicit noSprint/noMilestone), blockedOnly, overdueOnly and order. The endpoint is paged; use server order and independent filter parameters, not generic sort. Lookup by numeric ID still requires project authorization. Use the exact request and response DTOs in the reference below.

## Request examples

- Create: `POST /api/v1/projects/{projectId}/tasks` with `{"title":"Fix login","type":"BUG","priority":"HIGH"}`. Omit type/priority for TASK/MEDIUM; backend chooses the key and initial column. Date values are ISO local dates; supply start and due together when setting a date range.
- Update: `PATCH /api/v1/projects/{projectId}/tasks/{taskId}` with `{"priority":"HIGHEST"}`. Omitted/null fields remain unchanged. Examples of clearing are `{"clearEstimate":true}`, `{"clearDescription":true}`, `{"clearDates":true}` and `{"assigneeIds":[],"labels":[]}`. Do not send both singular and plural assignees or set and clear the same field.
- Board ordering: `PUT /api/v1/projects/{projectId}/tasks/{taskId}/position`; Scrum backlog ordering: `PUT /api/v1/projects/{projectId}/tasks/{taskId}/backlog-rank`. Use the corresponding request declarations, not the numeric ranks from responses.
- After an explicit user confirmation, supported task-update flags are `confirmBlocked`, `confirmOpenSubtasks` and `confirmScheduleConflict`. All default to false. Do not set these pre-emptively.

## Implementation reference

- REST: [Tasks](reference/api/tasks.md).
- [task DTOs and enums](reference/dto/task.md).
- [TaskApiService](../src/main/java/team/sprintory_backend/task/services/TaskApiService.java).
- [SubtaskService](../src/main/java/team/sprintory_backend/task/services/SubtaskService.java).
- [TaskRanks](../src/main/java/team/sprintory_backend/task/services/TaskRanks.java).
- [TaskStatusHistoryService](../src/main/java/team/sprintory_backend/task/services/TaskStatusHistoryService.java).
- [TaskAssignees](../src/main/java/team/sprintory_backend/task/services/TaskAssignees.java).
- [TaskSpecifications](../src/main/java/team/sprintory_backend/task/repositories/TaskSpecifications.java).
- Related: [board-docs](board-docs.md), [dependencies-docs](dependencies-docs.md), [schedule-docs](schedule-docs.md), [task-history-docs](task-history-docs.md), [multiple-assignees-docs](multiple-assignees-docs.md), [ai-docs](ai-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
