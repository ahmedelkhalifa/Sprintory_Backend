# Task history

## Overview

Every task has a history: a list of what changed, who changed it and when. It answers questions such as "Who moved this back to In Progress?" or "When did the estimate change?".

The history is written automatically and can't be edited or deleted by anyone. Subtasks have their own history.

It is not the same as the [audit log](audit-log-docs.md), which records important actions in the whole workspace and is only for workspace admins.

## Who can do what

| Action | Who |
| --- | --- |
| Read a task's history | Every project member |
| Edit or delete entries | Nobody |

## How it works

### What is recorded

| Group | Entry types |
| --- | --- |
| The task itself | `CREATED`, `FIELD_CHANGED`, `RESTORED` |
| Subtasks (on the parent task) | `SUBTASK_ADDED`, `SUBTASK_REMOVED` |
| Comments | `COMMENT_DELETED` |
| Dependencies (on both tasks) | `DEPENDENCY_ADDED`, `DEPENDENCY_REMOVED` |
| Sprints | `SPRINT_SCOPE_CHANGED`, `CARRIED_OVER` |
| Files | `ATTACHMENT_ADDED`, `ATTACHMENT_REMOVED`, `PROJECT_FILE_ATTACHED`, `PROJECT_FILE_DETACHED` |
| Time | `TIME_ENTRY_ADDED`, `TIME_ENTRY_CHANGED`, `TIME_ENTRY_DELETED` |

A `FIELD_CHANGED` entry names the field and shows the old and new value, for example `PRIORITY`: `LOW` → `HIGH`. This covers the title, type, priority, status, assignees, estimate, labels, dates and milestone. It also covers the resolution an open task gets when its project is completed. One edit that changes three fields creates three entries.

### What is not recorded

- the text of comments and descriptions, and the notes of time entries; the entry only says that something changed
- moving a card within its column, or reordering the backlog
- saving without changing anything
- new or edited comments, which have [their own section](comments-docs.md)
- people being unassigned because they left the project

### Names stay as they were

Entries store the names of people, columns, sprints and milestones as they were at that moment. Renaming a column later does not change the past, and a person who has left still appears with their name.

### Changes not made by hand

- **Assistant:** when someone applies a proposal of the [assistant](ai-docs.md), the entry shows that person and has the source `ASSISTANT`.
- **GitHub:** when a merged pull request moves a task, the name is for example "GitHub (PR #12)". The person's ID can then be empty.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/tasks/{taskId}/history` | Read the history of a task or subtask |

The newest entry comes first. Add `order=oldest` for the opposite order. The result is split into pages of 20 entries, or up to 100 with `size`.

Example: one entry of the response.

```json
{
  "id": 502,
  "type": "FIELD_CHANGED",
  "field": "STATUS",
  "oldValue": "To Do",
  "newValue": "In Progress",
  "refId": null,
  "actor": { "id": 31, "name": "Ada Lovelace" },
  "occurredAt": "2027-03-05T09:13:02Z",
  "source": null
}
```

All fields are in the [tasks reference](reference/api/tasks.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | `order` is not `newest` or `oldest`. |
| 403 | `ACCESS_DENIED` | A workspace admin who is not a member of the project. |
| 404 | `RESOURCE_NOT_FOUND` | The task does not exist, was deleted, or the person can't see its project. |

## For developers

- **One writer:** all entries go through [TaskStatusHistoryService](../src/main/java/team/sprintory_backend/task/services/TaskStatusHistoryService.java). Its methods must run inside the transaction of the action, so a failed action leaves no entry.
- **Status changes:** every code path that moves a task to another column must call `record`. It also triggers the notifications.
- **Other edits:** take a [TaskSnapshot](../src/main/java/team/sprintory_backend/task/services/TaskSnapshot.java) before changing the task and another one after it, then call `recordChanges`. Unchanged fields are skipped.
- **Private text:** never store comment text, descriptions, time notes, tokens or links as a value.
- **New types or fields** need a database migration, because the allowed values are checked there too.
- **Fields:** see the [task DTOs](reference/dto/task.md).

**Related guides:** [Tasks](tasks-docs.md) · [Comments](comments-docs.md) · [Audit log](audit-log-docs.md) · [Notifications](notifications-docs.md)
