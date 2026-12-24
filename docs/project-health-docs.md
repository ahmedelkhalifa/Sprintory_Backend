# Project health

## Overview

Project health answers one question at a glance: does this project need attention? It gives each project a label such as "Healthy" or "At risk" and shows the reasons for it.

The full card appears on the overview of a project. The label also appears on the project cards of a workspace. Health is calculated each time from existing data. Nothing is stored, and nobody has to set the label by hand.

## Who can do what

| Action | Who |
| --- | --- |
| See the health of a project | Every project member |
| See how many people have too much work | Project Manager, Product Owner, Scrum Master |

For everyone else, the number of overloaded people is hidden and does not affect their label. Two people can therefore see different labels for the same project. This is intended: the label must not reveal hidden information.

A workspace admin who is not in the project does not see its health.

## How it works

### The signals

| Signal | What it counts |
| --- | --- |
| Overdue tasks | Top-level tasks with a due date before today that are not done |
| Schedule conflicts | [Conflicts](schedule-docs.md) between task dates, dependencies and milestones |
| Overloaded people | Members who are allocated more than 100 % on at least one day of the next 8 weeks |
| Overdue milestones | [Milestones](milestones-docs.md) whose target date has passed while linked tasks are still open |
| Active sprint | Whether the sprint is on track, ahead or behind, as in the [burndown](burndown-docs.md) |

Kanban projects have no sprints, so their sprint signal is always empty.

### The label

The first rule that matches decides the label.

| Label | When |
| --- | --- |
| `COMPLETED` or `ARCHIVED` | The project is in that state. No signals are calculated |
| `AT_RISK` | A milestone is overdue, or the active sprint is behind |
| `NEEDS_ATTENTION` | There are overdue tasks, schedule conflicts or overloaded people |
| `HEALTHY` | None of the above |

The answer also contains `reasons`: every signal that found a problem, the most serious first. A project that is at risk because of a milestone therefore also shows its overdue tasks.

## Rules and limits

- Labels for a whole workspace page are requested together, for 1 to 100 projects at a time. Projects you cannot see are left out without an error.
- `overallocatedPeople: null` means that the number is hidden from you, not that it is zero.
- The values do not update live. Load them again when the page opens.
- Health is not the assistant's delay risk. It describes the current state; the [assistant](ai-docs.md) looks for tasks that may become late.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/health` | Health of one project |
| `GET /api/v1/workspaces/{workspaceId}/projects/health?ids=` | Health of several projects of a workspace |

Example: the health of project 12.

```http
GET /api/v1/projects/12/health
```

```json
{
  "projectId": 12,
  "lifecycleStatus": "ACTIVE",
  "today": "2027-02-10",
  "label": "AT_RISK",
  "reasons": ["OVERDUE_MILESTONES", "OVERDUE_TASKS"],
  "signals": {
    "overdueTasks": 3,
    "scheduleConflicts": 0,
    "overallocatedPeople": 0,
    "overdueMilestones": [
      { "id": 5, "name": "Beta release", "targetDate": "2027-02-01" }
    ],
    "activeSprint": { "id": 42, "name": "MOB Sprint 3", "burndownStatus": "ON_TRACK" }
  }
}
```

The endpoints and fields are in the [project health reference](reference/api/project-health.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | No ids, more than 100 ids, or an id that is not a number |
| 404 | `RESOURCE_NOT_FOUND` | The project or workspace does not exist, or you cannot see it |

## For developers

- **The label rule** is in [ProjectHealth](../src/main/java/team/sprintory_backend/health/services/ProjectHealth.java), which does not use the database. [ProjectHealthService](../src/main/java/team/sprintory_backend/health/services/ProjectHealthService.java) collects the signals.
- **Every signal comes from the service of its own page,** so the numbers always match. To change what "overdue" or "conflict" means, change it there, not here.
- **The request for several projects** repeats the same calculation for each one, so a card and the overview never disagree.
- **Fields:** see the [health DTOs](reference/dto/health.md).

**Related guides:** [Reports](reports-docs.md) · [Milestones](milestones-docs.md) · [Workload](workload-docs.md) · [Project lifecycle](project-lifecycle-docs.md) · [Assistant](ai-docs.md)
