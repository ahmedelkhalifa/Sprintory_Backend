# Projects

## Overview

A project is where a group of people plans and does its work. It belongs to one [workspace](workspaces-docs.md) and has its own members, board, tasks and settings.

Every project uses one of two ways of working, chosen when it is created:

- **Scrum:** work is done in [sprints](sprints-docs.md), planned from a backlog.
- **Kanban:** work flows continuously over the board, with optional limits on how many tasks may be in progress.

Projects are private. Only their members can see the work inside.

## Who can do what

| Action | Who |
| --- | --- |
| Create a project | Every workspace member |
| See the project, its members and its work | Every project member |
| See the project and its members, but not its tasks | Workspace admin who is not in the project |
| Change the name, description or sprint length | Project Manager or workspace admin |
| Add or remove people, add a team, change project roles | Project Manager or workspace admin |
| Change the board's columns | Project Manager or workspace admin |
| Complete, archive or restore the project | Project Manager or workspace admin |

All roles are explained in [roles and permissions](roles-docs.md).

## How it works

### Creating a project

The person chooses a name, a key, a template (Scrum or Kanban) and, if they like, a description. They become the project's first Project Manager.

The **key** is a short code such as `MOB`. Every task number starts with it: `MOB-1`, `MOB-2` and so on.

The board is created together with the project:

| Template | Columns at the start | Backlog | Sprints | Limits per column |
| --- | --- | --- | --- | --- |
| Scrum | To Do, In Progress, In Review, Done | Separate page | Yes | No |
| Kanban | Backlog, To Do, In Progress, Done | First column | No | Yes, none set at first |

The columns can be changed later. See [boards](board-docs.md).

### Adding people

Only people from the same workspace can be added, one by one or as a whole [team](teams-docs.md). New members get the Member role, and a Project Manager can then give them other roles.

### Removing people

A removed person loses access at once. They are unassigned from the project's tasks and stop watching them. Their current allocation ends, future ones are removed, and their calendar link to the project stops working. They stay in the workspace and in their teams.

### Finding projects

The project list shows members only their own projects, while workspace admins see all of them. Archived projects are hidden unless they are asked for, with `showArchived=true` or `status=ARCHIVED`.

A finished project can be completed or archived. See [project lifecycle](project-lifecycle-docs.md).

## Rules and limits

- The key and the template can't be changed after creation.
- A key has 2 to 10 letters or digits, starts with a letter, is saved in capital letters and is unique within the workspace.
- A name has at most 100 characters. Two projects may have the same name.
- A project always has at least one Project Manager.
- The default sprint length is 14 days and can be set from 2 to 90. It applies to Scrum projects only, and only to new sprints.
- Up to 100 people can be added in one request. If one of them is not a workspace member, nobody is added.
- A single project can't be deleted, only archived. Projects are deleted together with their workspace.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/workspaces/{workspaceId}/projects` | List or search projects |
| `POST /api/v1/workspaces/{workspaceId}/projects` | Create a project |
| `GET /api/v1/projects/{projectId}` | Get a project, with the person's own roles and permissions |
| `PATCH /api/v1/projects/{projectId}` | Change the settings |
| `GET /api/v1/projects/{projectId}/board` | Get the board with its columns |
| `GET /api/v1/projects/{projectId}/members` | List or search the members |
| `POST /api/v1/projects/{projectId}/members` | Add people |
| `PUT /api/v1/projects/{projectId}/members/{userId}/roles` | Set a member's project roles |
| `DELETE /api/v1/projects/{projectId}/members/{userId}` | Remove a person |

Example: create a Scrum project in workspace 3.

```http
POST /api/v1/workspaces/3/projects
Content-Type: application/json

{
  "name": "Mobile App",
  "key": "MOB",
  "template": "SCRUM",
  "description": "The iOS and Android app."
}
```

All project endpoints and fields are in the [projects reference](reference/api/projects.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid, for example the key. |
| 400 | `BAD_REQUEST` | A person or team does not belong to this workspace, or the sprint length is not allowed. |
| 400 | `INVALID_PROJECT_ROLES` | The chosen roles are not allowed. See [roles](roles-docs.md). |
| 403 | `ACCESS_DENIED` | The person can see the project, but their role does not allow this action. |
| 404 | `RESOURCE_NOT_FOUND` | The project does not exist, or the person can't see it. |
| 409 | `PROJECT_KEY_TAKEN` | Another project in the workspace uses this key. |
| 409 | `LAST_PROJECT_MANAGER` | The project would be left without a Project Manager. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [ProjectService](../src/main/java/team/sprintory_backend/project/services/ProjectService.java) for settings and membership.
- **Access checks:** every check inside a project goes through [ProjectAccess](../src/main/java/team/sprintory_backend/project/services/ProjectAccess.java) and asks for a permission, never for a role.
- **Templates:** each template has one strategy class that gives its default columns and features. [ProjectBoardStrategies](../src/main/java/team/sprintory_backend/project/strategy/ProjectBoardStrategies.java) stops the application at startup if a template has none or more than one. The board is created in the same transaction as the project.
- **Locking:** role changes and removals lock the project row, so two Project Managers can't step down at the same moment.
- **Task numbers** come from a counter on the project that only goes up, so a number is never used twice.
- **Fields:** see the [project DTOs](reference/dto/project.md).

**Related guides:** [Roles and permissions](roles-docs.md) · [Boards](board-docs.md) · [Tasks](tasks-docs.md) · [Project charter](project-charter-docs.md) · [Project lifecycle](project-lifecycle-docs.md)
