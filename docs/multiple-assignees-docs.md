# Multiple assignees

## Overview

A task or subtask can be assigned to several people, to one person or to nobody. All assignees are equal: there is no main assignee.

A task and its subtasks are assigned separately. Assigning someone to a task does not assign them to its subtasks.

## Who can do what

| Action | Who |
| --- | --- |
| See who is assigned | Every project member |
| Change the assignees | Every project member except Viewers |
| Be assigned | Every project member |

## How it works

### Changing the assignees

A request always sends the complete list in `assigneeIds`. The new list replaces the old one:

| Sent when editing | Result |
| --- | --- |
| `"assigneeIds": [7, 12]` | Exactly these two people are assigned |
| `"assigneeIds": []` | Nobody is assigned |
| Field left out | The assignees stay as they are |

People who are newly added get a notification and start watching the task. Those who stay or are removed get no assignment notification. The task history records the old and the new list of names.

### Effect on other features

| Feature | With several assignees |
| --- | --- |
| Task list and timeline filters | A task matches if any of its assignees matches |
| My Work and personal calendar feed | The task appears for each assignee |
| Workload | The task counts as one open task for each assignee |
| Project progress and story points | The task counts once |
| Notification that a task is no longer blocked | Every assignee gets it |

The task list can also search in subtasks: with `includeSubtaskAssignees=true`, it returns a task when one of its subtasks is assigned to the person. Each task still appears only once.

### When someone leaves

A person who leaves the project or the workspace is removed from their tasks. The other assignees stay.

## Rules and limits

- Every assignee must be a member of the project. If one of them is not, the whole change is refused.
- A person listed twice counts once.
- The older field `assigneeId` holds a single person and still works for older clients. In responses it shows only the assignee with the lowest ID, so new clients should use `assigneeIds`.
- A request can use the list, the single field or `clearAssignee`, but not more than one of them.

## Main endpoints

Assignees are part of the normal [task endpoints](tasks-docs.md#main-endpoints) for creating and editing tasks and subtasks.

Example: assign two people to a task.

```http
PATCH /api/v1/projects/8/tasks/55
Content-Type: application/json

{
  "assigneeIds": [7, 12]
}
```

Example: list the bugs of two people, including tasks where they only have a subtask.

```http
GET /api/v1/projects/8/tasks?assigneeIds=7,12&includeSubtaskAssignees=true&type=BUG
```

All fields and filters are in the [tasks reference](reference/api/tasks.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | Someone in the list is not a project member, or different ways of assigning were combined. |
| 400 | `VALIDATION_ERROR` | An ID in the list is not valid, or a new task was sent with both `assigneeId` and `assigneeIds`. |

The other errors are the same as for [tasks](tasks-docs.md#common-errors).

## For developers

- **Where the rules are:** [TaskAssignees](../src/main/java/team/sprintory_backend/task/services/TaskAssignees.java) reads the requested list, compares it with the current one and returns the newly added people. Tasks and subtasks both use it.
- **Membership:** foreign keys in the database make sure that only project members are assigned.
- **Counting:** joining tasks with their assignees returns one row per person. Queries for lists, totals and points must not count such a task twice.
- **GitHub moves:** when a merged pull request moves a task with several assignees, the history names GitHub only and does not pick one of the people.
- **Fields:** see the [task DTOs](reference/dto/task.md).

**Related guides:** [Tasks](tasks-docs.md) · [Notifications](notifications-docs.md) · [Workload](workload-docs.md) · [Timeline](schedule-docs.md)
