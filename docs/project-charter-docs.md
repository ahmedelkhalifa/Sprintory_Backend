# Project charter

## Overview

The charter is a short description of why a project exists. It helps everyone agree on the direction before and during the work.

It has three parts:

- **Goals:** what the project should achieve and how success is measured
- **Scope:** what is included and what is not
- **Stakeholders:** the people and organizations that have an interest in the project

Every project has a charter. It starts empty, and filling it in is optional.

## Who can do what

| Action | Who |
| --- | --- |
| Read the charter and its history | Every project member |
| Change goals, scope and stakeholders | Project Manager or Product Owner |

Workspace admins who are not in the project can't open the charter, because it can contain the contact details of stakeholders.

## How it works

### Goals

Each goal has a title and, optionally, a success measure, such as "Reduce onboarding time" with "Under 1 day". Goals are kept in an order that the editors can change.

### Scope

Scope has two texts, "in scope" and "out of scope". Both support formatting such as bold text, lists and links.

### Stakeholders

A stakeholder has a name and, optionally, an organization, a role in the project, an email address, and a low, medium or high level of interest and influence. A stakeholder doesn't need a Sprintory account, but can be linked to a workspace member.

Adding someone as a stakeholder gives them no access to the project.

### History

Every change to the goals and the scope is recorded with the old value, the new value, the person and the time. Changes to stakeholders are not recorded there, to protect their contact details.

## Rules and limits

- A goal title has at most 200 characters, a success measure at most 1,000.
- Both scope texts are saved together. Leaving one out clears it.
- To change the order, send all goals of the project, each exactly once.
- The history can't be edited or deleted.
- In a completed or archived project, the charter can be read but not changed.
- Changes to the charter don't send notifications.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/charter` | Get the whole charter |
| `GET /api/v1/projects/{projectId}/charter/history` | List changes to goals and scope, newest first |
| `POST /api/v1/projects/{projectId}/charter/goals` | Add a goal |
| `PUT /api/v1/projects/{projectId}/charter/goals/order` | Change the order of the goals |
| `PUT /api/v1/projects/{projectId}/charter/scope` | Save both scope texts |
| `POST /api/v1/projects/{projectId}/charter/stakeholders` | Add a stakeholder |

Example: add a goal.

```http
POST /api/v1/projects/21/charter/goals
Content-Type: application/json

{
  "title": "Reduce onboarding time",
  "successMeasure": "Under 1 day"
}
```

The charter's `canEdit` field tells a client whether to show the edit buttons.

All charter endpoints and fields are in the [project charter reference](reference/api/project-charter.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is missing, too long or not valid. |
| 400 | `BAD_REQUEST` | The new order doesn't contain every goal exactly once, or the linked person is not in this workspace. |
| 400 | `INVALID_RICH_TEXT` | A scope text contains formatting that is not allowed. |
| 403 | `ACCESS_DENIED` | The person is in the project, but their role can't edit the charter. |
| 404 | `RESOURCE_NOT_FOUND` | The goal or stakeholder does not exist, or the person is not in the project. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [ProjectCharterService](../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java).
- **Locking:** every change locks the project row, so two people can't reorder goals at the same moment. The change and its history entry are saved together.
- **Scope texts** are TipTap JSON sent as a string and checked by the same parser as comments. The allowed format is described in [mentions](mentions-docs.md). Show them with a safe viewer, never as raw HTML.
- **Stakeholder contact details** must not appear in the history, in logs or in notifications.
- **Fields:** see the [project DTOs](reference/dto/project.md).

**Related guides:** [Projects](projects-docs.md) · [Roles and permissions](roles-docs.md) · [Project lifecycle](project-lifecycle-docs.md)
