# Burndown and velocity

## Overview

These two charts help a Scrum team see how it is doing.

- The **burndown** shows one sprint: how much work is left each day, next to an ideal line that reaches zero on the last day. It answers "Are we on track?".
- The **velocity** chart shows the last sprints: how much the team planned and how much it finished. It answers "How much can we take on next time?".

Both charts are calculated by the backend and are read-only. They exist only in Scrum projects.

## Who can do what

| Action | Who |
| --- | --- |
| See both charts | Every project member |

A workspace admin who is not a member of the project can't see them.

## How it works

### Burndown

The burndown works for a sprint that has been started: active, completed or cancelled. It can count story points or tasks.

- **Committed:** the work planned when the sprint started. Both lines begin here.
- **Ideal line:** falls evenly to zero on the end date. By default it falls only from Monday to Friday; it can also use every calendar day.
- **Actual line:** the work that is not yet in a Done column at the end of each day. Today's value is always live.
- **Scope changes:** work added to the sprint raises the actual line, and work removed lowers it. A changed estimate has the same effect. The ideal line does not move.

For example, with 30 points and 10 working days the ideal line falls by 3 points a day.

An active sprint also gets a label, based on today's difference between the actual and the ideal line:

| Label | Meaning |
| --- | --- |
| `BEHIND` | More than 10% of the committed work above the ideal line |
| `AHEAD` | More than 10% below it |
| `ON_TRACK` | Anything in between |

### Where the daily numbers come from

The system saves the sprint's totals once per day: when the sprint starts, every night at 23:55 UTC, and when it is closed or cancelled. If a night is missed, the chart repeats the value of the day before. After a sprint has ended, its chart never changes.

### Velocity

The chart shows committed and completed points of the last 6 completed sprints, oldest first. The number of sprints can be set from 1 to 20.

The average uses the last 3 completed sprints, or fewer if there are not three yet. The [capacity suggestion](sprints-docs.md#1-plan) in sprint planning uses the same average.

## Rules and limits

- Only top-level tasks count. Subtasks follow their parent.
- A task without an estimate counts as 0 points. The response says how many such tasks there are.
- A task that is not finished when the sprint closes gives no points, even if most of its subtasks are done.
- Cancelled sprints have a burndown, but never count towards velocity.
- Sprints imported from Jira without points have no ideal line and are left out of velocity.
- Public holidays are not considered.
- All days are UTC days.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/sprints/{sprintId}/burndown` | Read the burndown of a sprint |
| `GET /api/v1/projects/{projectId}/velocity` | Read the velocity of the last sprints |
| `GET /api/v1/sprints/{sprintId}/scope-history` | List tasks added to or removed from a started sprint |

Example: a burndown in tasks, with an ideal line that includes weekends.

```http
GET /api/v1/sprints/42/burndown?unit=tasks&days=calendar
```

Without parameters, `unit` is `points` and `days` is `working`.

The response contains the lists `dates`, `ideal`, `actual` and `scopeChanges`, all of the same length. The first entry is the start of the sprint. An empty value (`null`) means that there is no data for that day, for example because it is in the future; it does not mean zero.

All fields are in the [sprints reference](reference/api/sprints.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | A parameter is not valid, or the project is a Kanban project. |
| 403 | `ACCESS_DENIED` | A workspace admin who is not a member of the project. |
| 404 | `RESOURCE_NOT_FOUND` | The sprint or project does not exist, or the person can't see it. |
| 409 | `CONFLICT` | The sprint has not started yet. |

## For developers

- **Where the rules are:** [BurndownCalculator](../src/main/java/team/sprintory_backend/sprint/services/BurndownCalculator.java) builds the whole burndown and does not use the database, so rule changes are easy to test there. [SprintService](../src/main/java/team/sprintory_backend/sprint/services/SprintService.java) loads the data for both charts.
- **Daily totals:** only [SprintSnapshotWriter](../src/main/java/team/sprintory_backend/sprint/services/SprintSnapshotWriter.java) saves them. There is one row per sprint and day, and saving again replaces it. [SprintSnapshotJob](../src/main/java/team/sprintory_backend/sprint/services/SprintSnapshotJob.java) runs every night.
- **Closing a sprint:** the last totals must be saved before unfinished tasks are moved out, or the chart would end at zero.
- **One average:** velocity and the capacity suggestion share the same query and calculation. Change them together.
- **Fields:** see the [sprint DTOs](reference/dto/sprint.md).

**Related guides:** [Sprints](sprints-docs.md) · [Reports](reports-docs.md) · [Project health](project-health-docs.md)
