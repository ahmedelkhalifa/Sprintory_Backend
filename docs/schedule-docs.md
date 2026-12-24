# Timeline

## Overview

The timeline (a Gantt chart) shows the project's tasks as bars on a calendar, from their start date to their due date. Arrows show which task blocks which, and diamonds show the milestones.

It also points out **schedule conflicts**: places where the dates don't fit together, such as a task that starts before the task blocking it is finished.

The timeline is for reading. Dates are changed on the task itself.

## Who can do what

| Action | Who |
| --- | --- |
| See the timeline | Every project member |
| Set, change and remove a task's dates | Every project member except Viewers |

A workspace admin who is not a member of the project can't see its timeline.

## How it works

### What is shown

- **Bars:** every top-level task with dates. Subtasks are not shown.
- **Arrows:** [dependencies](dependencies-docs.md) between two tasks that are both visible.
- **Diamonds:** the project's [milestones](milestones-docs.md).
- **Unscheduled list:** tasks without dates, with a hint if they block or wait for other tasks.

The view can be filtered by assignee, status, sprint, milestone, type and date range, and can hide finished tasks. Filters affect only the bars; milestones and the unscheduled list always cover the whole project.

### Conflicts

| Type | When |
| --- | --- |
| `DEPENDENCY` | A task starts on or before the due date of an unfinished task that blocks it |
| `MILESTONE` | An unfinished task is due after the date of its milestone |

For example, if MOB-10 is due on 10 March and blocks MOB-11, then MOB-11 can start on 11 March without a conflict, but not on 10 March.

### Confirming new dates

If an edit gives a task a conflict it did not have before, the system answers with status 409, lists the conflicts and saves nothing. This also happens when a blocking task is moved too late for the task that waits for it.

To save anyway, send the same request again with `"confirmScheduleConflict": true`. A conflict that already existed never asks again.

## Rules and limits

- A task has both dates or neither. The due date can be the same as the start date, but not earlier.
- Dates have no time of day. "Today" is the server's date.
- The system never changes dates on its own, not even when a task moves to another sprint.
- Creating a task and removing its dates never ask for confirmation.
- In a completed or archived project, or an archived workspace, dates can only be read.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/schedule` | Read the timeline |
| `PATCH /api/v1/projects/{projectId}/tasks/{taskId}` | Set or remove a task's dates |

Example: set the dates of a task.

```http
PATCH /api/v1/projects/8/tasks/55
Content-Type: application/json

{
  "startDate": "2027-03-10",
  "dueDate": "2027-03-12"
}
```

Send `"clearDates": true` instead to remove both dates.

All filters and fields are in the [timeline reference](reference/api/schedule.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | A filter is not valid, only one date was sent, or the due date is before the start date. |
| 403 | `ACCESS_DENIED` | Viewers can't change dates. |
| 404 | `RESOURCE_NOT_FOUND` | The project or task does not exist, or the person can't see it. |
| 409 | `SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED` | The new dates create a conflict. `conflicts` lists the tasks and dates. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [ScheduleConflicts](../src/main/java/team/sprintory_backend/schedule/services/ScheduleConflicts.java) is the only place that decides what a conflict is. It does not use the database. The timeline, the confirmation, the progress report and project health all rely on it.
- **Reading:** [ScheduleService](../src/main/java/team/sprintory_backend/schedule/services/ScheduleService.java) finds the conflicts in the whole project and then keeps those that touch a visible task. A conflict can therefore name a task hidden by a filter.
- **Confirmation:** the service compares the conflicts before and after the new dates. This runs under the project row lock, before the task is changed.
- **Fields:** see the [timeline DTOs](reference/dto/schedule.md).

**Related guides:** [Tasks](tasks-docs.md) · [Dependencies](dependencies-docs.md) · [Milestones](milestones-docs.md) · [Project health](project-health-docs.md)
