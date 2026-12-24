# Allocations

## Overview

An allocation is a plan for how much of a person's working time goes to a project, for example "60% from 5 to 30 January". It helps a manager share people between projects on purpose instead of by accident.

An allocation is only a plan. It does not give access to the project, assign tasks, or say how much time was really spent; that is what [time logging](time-logging-docs.md) is for.

## Who can do what

| Action | Who |
| --- | --- |
| See everyone's allocations in the project | Project Manager, Product Owner, Scrum Master or workspace admin |
| See one's own allocations | Every project member except Viewers |
| Create, edit and delete allocations | Project Manager or workspace admin |
| Be allocated | Every project member except Viewers |

Workspace admins can manage allocations even in projects they are not a member of.

## How it works

### Two kinds

- A **project allocation** is the share of a person's time for the project.
- A **task allocation** is a part of that share, planned for one task.

A task allocation is never added on top. If Ada has 60% for the project and 25% for a task in it, her total is still 60%.

### Checking the load before saving

While a manager fills in the form, the load check shows the person's highest total on any day of the period. It adds this project and the person's other active projects in the same workspace. The other projects are shown only as a sum, never by name.

> 50% from 1 to 10 January and 60% from 5 to 20 January give a peak of 110%, from 5 to 10 January.

More than 100% is allowed. The [workload](workload-docs.md) page shows who is overbooked.

### Warnings for task allocations

| Warning | Meaning |
| --- | --- |
| `NO_PROJECT_ALLOCATION` | The person has a task allocation on a day without a project allocation |
| `EXCEEDS_PROJECT_ALLOCATION` | The task allocations add up to more than the project allocation |

Warnings never stop anyone from saving.

### When things change

- If a person leaves the project or becomes a Viewer, current allocations end that day and future ones are deleted. Past ones stay.
- If a task is deleted, its allocations are hidden. They come back when the task is restored.
- A completed or archived project no longer counts in a person's total.

The person is notified when a manager adds, changes or deletes their allocation.

## Rules and limits

- The share is a whole number from 1 to 100 percent.
- The start date is required. Without an end date, the allocation runs until further notice.
- A person can't have two overlapping allocations for the same project, or for the same task.
- Subtasks can't have allocations.
- When editing, the person and the task can't be changed.
- Calendar days are used, including weekends.
- The note is plain text of up to 200 characters.
- In a completed or archived project, or an archived workspace, allocations can only be read.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/allocations` | List the allocations of the project |
| `POST /api/v1/projects/{projectId}/allocations` | Create an allocation |
| `GET /api/v1/projects/{projectId}/allocations/load` | Check a person's load before saving |
| `PUT /api/v1/allocations/{allocationId}` | Edit an allocation |
| `DELETE /api/v1/allocations/{allocationId}` | Delete an allocation |
| `GET /api/v1/tasks/{taskId}/allocations` | List the allocations of a task |
| `GET /api/v1/projects/{projectId}/team-capacity/summary` | Read the summary for the project page |

Example: allocate 60% of a person's time to the project.

```http
POST /api/v1/projects/8/allocations
Content-Type: application/json

{
  "userId": 7,
  "percent": 60,
  "startDate": "2027-01-05",
  "endDate": "2027-01-30"
}
```

Add `taskId` to create a task allocation.

All allocation endpoints and fields are in the [allocations reference](reference/api/allocations-and-workload.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid, for example 0 or 101 percent. |
| 400 | `BAD_REQUEST` | The person or task can't be allocated, or the end date is before the start date. |
| 403 | `ACCESS_DENIED` | The person's role does not allow this action. |
| 404 | `RESOURCE_NOT_FOUND` | The allocation, task or project does not exist, or the person can't see it. |
| 409 | `ALLOCATION_OVERLAP` | The person already has an allocation in this period. The message names it. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [AllocationService](../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java) contains the rules. [AllocationLoad](../src/main/java/team/sprintory_backend/allocation/services/AllocationLoad.java) calculates peaks and warnings without using the database.
- **Overlaps:** the database does not prevent them. Every change locks the project row and then checks for overlaps. New code that writes allocations must do the same.
- **Deleted tasks:** allocations of a deleted task are not hidden automatically. Queries in [AllocationRepository](../src/main/java/team/sprintory_backend/allocation/repositories/AllocationRepository.java) must use its `LIVE_TASK` condition.
- **Leaving a project:** every code path that removes a person or makes them a Viewer must also end their allocations.
- **Permissions:** check the permissions, not the role names. Only people with `ALLOCATION_VIEW_OWN` can be allocated.
- **Fields:** see the [allocation DTOs](reference/dto/allocation.md).

**Related guides:** [Workload](workload-docs.md) · [Projects](projects-docs.md) · [Roles](roles-docs.md) · [Time logging](time-logging-docs.md)
