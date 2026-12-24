# Tasks

## Overview

A task is one piece of work in a project: a story, a general task or a bug. It says what has to be done, who does it, how important it is and how far it has got.

Every task has a short key such as `MOB-42`, made from the project key and a number. People use the key to talk about the task, search for it and link GitHub pull requests to it.

A task can be split into subtasks. Almost everything else in a project builds on tasks: the board, sprints, milestones, the timeline, time logging and reports.

## Who can do what

| Action | Who |
| --- | --- |
| See, list and search tasks, and read their history | Every project member |
| Create, edit, delete and restore tasks and subtasks | Every project member except Viewers |
| Move tasks on the board | Every project member except Viewers |
| Reorder the backlog of a Scrum project | Product Owner |

A workspace admin who is not a member of the project can't see or change its tasks.

## How it works

### What a task contains

| Field | Rules |
| --- | --- |
| Key | Given by the system. It never changes and is never used again, even after the task is deleted. |
| Title | Required, up to 255 characters |
| Type | `STORY`, `TASK` (default) or `BUG` |
| Priority | `HIGHEST`, `HIGH`, `MEDIUM` (default), `LOW` or `LOWEST` |
| Status | The board column the task is in. A new task starts in the first column. |
| Assignees | Any number of project members, see [Multiple assignees](multiple-assignees-docs.md) |
| Estimate | Story points, a whole number from 0 |
| Start and due date | Both or neither, see [Timeline](schedule-docs.md) |
| Labels | Up to 20 free-text tags of up to 50 characters each |
| Description | Formatted text that can [mention](mentions-docs.md) people and teams |

### The backlog

New tasks start in the backlog. What that means depends on the project:

- **Scrum:** the backlog is the list of tasks that are in no sprint. The Product Owner sorts it by importance.
- **Kanban:** the backlog is simply the first column of the board, called "Backlog".

### Editing and moving

An edit changes only the fields that are sent. To empty a field, the request uses a clear flag such as `clearEstimate` or `clearDates`.

Changing the status in an edit puts the task last in the new column. To drop it at an exact place, as in a drag and drop, use the position endpoint.

### Confirmations

Some changes are allowed but probably not intended. The system then answers with status 409 and changes nothing. After the person confirms, the same request is sent again with the matching flag:

| Situation | Flag to add |
| --- | --- |
| The task moves to a Done column while subtasks are still open | `confirmOpenSubtasks` |
| The task moves forward while another task [blocks](dependencies-docs.md) it | `confirmBlocked` |
| New dates create a [schedule conflict](schedule-docs.md) | `confirmScheduleConflict` |

One request can need more than one confirmation. Keep the flags that were already confirmed when sending it again.

### Subtasks

A subtask is a small step of a task. It has its own key, status, assignees, labels, description and history, but:

- its estimate is in minutes, not story points
- it can't have subtasks of its own
- it is not a card on the board and does not appear in the task list
- it follows its parent's sprint and milestone

The parent shows its progress, for example 3 of 5 subtasks done.

### Deleting and restoring

A deleted task disappears from every list, but it is kept in the database and can be restored with its old key. Deleting a task also deletes its subtasks. Restoring it brings back exactly those subtasks, and not the ones that had been deleted earlier.

If the task's column no longer exists, the restored task goes to the first column.

## Rules and limits

- An assignee must be a member of the project.
- Labels that differ only in upper and lower case count as the same label.
- A subtask can't be restored while its parent is deleted.
- Tasks that belong to an ended sprint can't be edited, moved or deleted, and neither can their subtasks. Comments, attachments and time logging still work.
- In a completed or archived project, or an archived workspace, tasks can only be read.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/tasks` | List and search tasks |
| `POST /api/v1/projects/{projectId}/tasks` | Create a task |
| `GET /api/v1/projects/{projectId}/tasks/{taskId}` | Read a task |
| `PATCH /api/v1/projects/{projectId}/tasks/{taskId}` | Edit a task |
| `DELETE /api/v1/projects/{projectId}/tasks/{taskId}` | Delete a task or subtask |
| `POST /api/v1/projects/{projectId}/tasks/{taskId}/restore` | Restore a deleted task or subtask |
| `PUT /api/v1/projects/{projectId}/tasks/{taskId}/position` | Move a task on the board |
| `PUT /api/v1/projects/{projectId}/tasks/{taskId}/backlog-rank` | Reorder the Scrum backlog |
| `POST /api/v1/projects/{projectId}/tasks/{parentId}/subtasks` | Create a subtask |
| `PATCH /api/v1/projects/{projectId}/tasks/{parentId}/subtasks/{subtaskId}` | Edit a subtask |

The task list can be filtered by text, type, priority, status, assignee, label, sprint and milestone, and can show only blocked or only overdue tasks. The `order` parameter is `newest` (default), `board` or `backlog`.

Example: create a bug for one person.

```http
POST /api/v1/projects/8/tasks
Content-Type: application/json

{
  "title": "Login fails on Safari",
  "type": "BUG",
  "priority": "HIGH",
  "assigneeIds": [7],
  "estimate": 3,
  "labels": ["backend"]
}
```

All task endpoints and fields are in the [tasks reference](reference/api/tasks.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid, for example an empty title. |
| 400 | `BAD_REQUEST` | A value does not fit this project, for example an assignee who is not a member or a column of another board. |
| 400 | `INVALID_RICH_TEXT` | The description is not in the expected format. |
| 400 | `INVALID_MENTION` | The description mentions someone who is not in the project. |
| 403 | `ACCESS_DENIED` | The person's role does not allow this action. |
| 404 | `RESOURCE_NOT_FOUND` | The task or project does not exist, was deleted, or can't be seen by this person. |
| 409 | `OPEN_SUBTASKS_CONFIRMATION_REQUIRED` | The task has open subtasks. Confirm to continue. |
| 409 | `BLOCKED_TASK_CONFIRMATION_REQUIRED` | The task is blocked. Confirm to continue. |
| 409 | `SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED` | The new dates create a conflict. Confirm to continue. |
| 409 | `CONFLICT` | The task's sprint has ended, or the project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [TaskApiService](../src/main/java/team/sprintory_backend/task/services/TaskApiService.java) for tasks, and for deleting and restoring subtasks. [SubtaskService](../src/main/java/team/sprintory_backend/task/services/SubtaskService.java) creates, lists and edits subtasks; the normal task edit refuses them.
- **Deleted tasks:** `Task` has a filter that hides deleted rows from every JPA query. Native SQL does not get this filter and must check `deleted_at is null` itself.
- **Keys:** the number comes from a counter on the project row, which never goes down. Raising the counter also locks the row, so two tasks never get the same key.
- **Order:** board positions and backlog ranks are stored 1,000,000 apart, see [TaskRanks](../src/main/java/team/sprintory_backend/task/services/TaskRanks.java). A move takes the middle between two neighbours, so usually only one row changes. The list is renumbered when there is no room left.
- **Locking:** creating, moving, and changing a status or dates happen under the project row lock. Read the last position of a column before the task joins it.
- **History:** every change of column must go through [TaskStatusHistoryService](../src/main/java/team/sprintory_backend/task/services/TaskStatusHistoryService.java), which also triggers the notifications.
- **Ended sprints:** new code that edits, moves or deletes tasks must call `TaskApiService.requireOpenSprint`.
- **Fields:** see the [task DTOs](reference/dto/task.md).

**Related guides:** [Boards](board-docs.md) · [Multiple assignees](multiple-assignees-docs.md) · [Dependencies](dependencies-docs.md) · [Sprints](sprints-docs.md) · [Task history](task-history-docs.md) · [Comments](comments-docs.md)
