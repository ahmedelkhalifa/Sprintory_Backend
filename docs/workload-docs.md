# Workload

## Overview

The workload page shows how busy each person is, day by day or week by week. It adds up a person's [allocations](allocations-docs.md) in all active projects of the workspace and warns when the total is more than 100%.

A manager can use it to notice early that someone is overbooked. The page is read-only; to fix a problem, change the allocations.

## Who can do what

| Action | Who |
| --- | --- |
| See everyone's workload in the project | Project Manager, Product Owner or Scrum Master |
| See one's own workload | Every project member except Viewers |

Viewers can't open the page. Workspace admins can open it only if they are a member of the project, and then see what their project role allows.

## How it works

### Levels

| Level | Total |
| --- | --- |
| `NOT_ALLOCATED` | 0% |
| `NORMAL` | 1–80% |
| `NEAR_FULL` | 81–100% |
| `OVERALLOCATED` | More than 100% |

### Days and weeks

The daily view shows the total of each day. The weekly view shows the **busiest day** of the week, not an average, so a short overload is not hidden. The dates of the busiest days are listed too.

Each total is split into this project and all other projects together. Other projects are never named.

### Warnings

Days in a row above 100% are combined into one warning with its start, end and highest total.

### Summary on the project page

The project page has a small card with the most important numbers. Managers see how many people are overbooked in the next 8 weeks and the three busiest people of this week. Members see only their own highest total.

## Rules and limits

- Only project allocations count. Task allocations are already part of them.
- Only current project members with a role other than Viewer are listed, including those without any allocation.
- Completed and archived projects don't count.
- The weekly view shows 8 weeks by default and up to 26. The daily view shows 28 days by default and up to 62.
- Weeks start on Monday. Weekends count like other days, and public holidays are not considered.
- The number of open tasks next to each person is the current one, whatever period is shown.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/workload` | Read the workload table and its warnings |
| `GET /api/v1/projects/{projectId}/team-capacity/summary` | Read the summary for the project page |

Example: the workload per day for four weeks.

```http
GET /api/v1/projects/8/workload?granularity=day&from=2027-01-18&to=2027-02-14
```

Send both dates or neither. `granularity` is `week` (default) or `day`.

All fields are in the [allocations and workload reference](reference/api/allocations-and-workload.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | The dates or `granularity` are not valid, or the period is too long. |
| 403 | `ACCESS_DENIED` | The person is a Viewer. |
| 404 | `RESOURCE_NOT_FOUND` | The project does not exist, or the person is not a member of it. |

## For developers

- **Where the rules are:** [WorkloadService](../src/main/java/team/sprintory_backend/allocation/services/WorkloadService.java) decides what a person may see and loads the data. [AllocationLoad](../src/main/java/team/sprintory_backend/allocation/services/AllocationLoad.java) calculates the totals and warnings without using the database.
- **Ties:** if several days of a week have the same highest total, the split between projects comes from the first of them.
- **Privacy:** never return names, IDs or single shares of other projects.
- **Two scopes:** the summary has `scope` for allocations and `workloadScope` for workload. They can differ, for example for a workspace admin.
- **Queries:** people, allocations and open tasks are each loaded with one query, not one per person.
- **Fields:** see the [allocation DTOs](reference/dto/allocation.md).

**Related guides:** [Allocations](allocations-docs.md) · [Project health](project-health-docs.md) · [Reports](reports-docs.md)
