# Milestones

## Overview

A milestone is an important date in a project, such as "Beta release" or "Client demo". Tasks are linked to it, and it shows how much of that work is finished and whether the date is at risk.

A milestone is not a sprint. A sprint is a period in which the team works; a milestone is a date for the business and can cover several sprints. Milestones work in both Scrum and Kanban projects.

## Who can do what

| Action | Who |
| --- | --- |
| See milestones and their progress | Every project member |
| Create, edit, delete and restore milestones | Project Manager or Product Owner |
| Link tasks to a milestone and unlink them | Every project member except Viewers |

## How it works

### Linking tasks

A task can be linked from its own page, or many tasks can be added at once from the milestone. A task belongs to at most one milestone, so adding it to another one moves it. Subtasks follow their parent and are not counted separately.

### Progress

Progress is calculated from the linked tasks every time it is read:

- If at least one linked task has story points, progress is finished points out of all points.
- Otherwise it is finished tasks out of all tasks.

For example, a milestone has tasks of 5, 3 and 2 points and the first one is done. Its progress is 5 of 10 points, or 50%. Percentages are rounded down.

### Status

| Status | Meaning |
| --- | --- |
| `EMPTY` | No tasks are linked |
| `REACHED` | Every linked task is finished |
| `OVERDUE` | Some tasks are open and the date has passed |
| `UPCOMING` | Some tasks are open and the date is today or later |

The status looks at tasks, not points. A milestone can therefore show 100% of its points and still not be reached, if a task without an estimate is open.

### Deleting and restoring

Deleting a milestone keeps its tasks but unlinks them. The milestone can be restored right after, for example with an "Undo" button, but its tasks have to be linked again.

## Rules and limits

- A project can have up to 50 milestones.
- Names have up to 100 characters and must be different from each other, ignoring upper and lower case. The name of a deleted milestone can be used again.
- The target date is required and may be in the past.
- The description is plain text of up to 500 characters.
- Up to 100 tasks can be added in one request. If one of them can't be linked, none is.
- In a completed or archived project, or an archived workspace, milestones can only be read.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/milestones` | List milestones, earliest date first |
| `POST /api/v1/projects/{projectId}/milestones` | Create a milestone |
| `GET /api/v1/milestones/{milestoneId}` | Read a milestone |
| `PUT /api/v1/milestones/{milestoneId}` | Edit a milestone |
| `DELETE /api/v1/milestones/{milestoneId}` | Delete a milestone |
| `POST /api/v1/milestones/{milestoneId}/restore` | Restore a deleted milestone |
| `POST /api/v1/milestones/{milestoneId}/tasks` | Link several tasks |
| `PUT /api/v1/tasks/{taskId}/milestone` | Set or remove the milestone of one task |

Example: create a milestone.

```http
POST /api/v1/projects/8/milestones
Content-Type: application/json

{
  "name": "Beta release",
  "targetDate": "2027-03-15",
  "description": "First version for test users."
}
```

The tasks of a milestone come from the [task list](tasks-docs.md#main-endpoints) with `milestoneId`. Use `noMilestone=true` for tasks without one.

All milestone endpoints and fields are in the [milestones reference](reference/api/milestones.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid, for example no target date. |
| 400 | `BAD_REQUEST` | A task or milestone can't be linked, for example a subtask or something from another project. |
| 403 | `ACCESS_DENIED` | The person's role does not allow this action. |
| 404 | `RESOURCE_NOT_FOUND` | The milestone, task or project does not exist, or the person can't see it. |
| 409 | `MILESTONE_NAME_TAKEN` | Another milestone in the project has this name. |
| 409 | `MILESTONE_LIMIT_REACHED` | The project already has 50 milestones. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [MilestoneService](../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java), including both ways of linking. The status rule is in [MilestoneStatus](../src/main/java/team/sprintory_backend/milestone/models/MilestoneStatus.java).
- **Nothing is stored:** progress and status are calculated on every read. One query counts the tasks of all milestones in a list.
- **Locking:** every change first locks the project row and then loads the milestone. This protects the name check, the limit of 50, and linking while someone else deletes the milestone.
- **Deleting** also unlinks deleted tasks, so that a restored task never points to a deleted milestone.
- **Linking is not part of the task edit.** It has its own endpoint and permission, and writes a task history entry.
- **Fields:** see the [milestone DTOs](reference/dto/milestone.md).

**Related guides:** [Tasks](tasks-docs.md) · [Timeline](schedule-docs.md) · [Project health](project-health-docs.md) · [Reports](reports-docs.md)
