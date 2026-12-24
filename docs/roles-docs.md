# Roles and permissions

## Overview

Roles decide what a person can see and do. Sprintory has two levels:

- **One role per workspace:** Admin or Member.
- **One or more roles per project:** for example Scrum Master in one project and Viewer in another.

A role is a set of permissions. Someone with several roles in a project has all their permissions together. An account itself has no role, so everything depends on the workspace and the project.

## Roles

### In a workspace

| Role | What it is for |
| --- | --- |
| Admin (`WORKSPACE_ADMIN`) | Manages the workspace, its people and teams, and can manage every project in it |
| Member (`WORKSPACE_MEMBER`) | Can create projects and be added to projects and teams |

The person who creates a workspace is its first admin. People who accept an invitation join as members.

### In a project

| Role | Available in | What it is for |
| --- | --- | --- |
| Project Manager (`PROJECT_MANAGER`) | Scrum, Kanban | Manages the project: settings, people, roles, board, allocations |
| Product Owner (`PRODUCT_OWNER`) | Scrum | Decides what is built and in which order |
| Scrum Master (`SCRUM_MASTER`) | Scrum | Plans, starts and closes sprints |
| Member (`MEMBER`) | Scrum, Kanban | Works on tasks. Shown as "Developer" in Scrum projects |
| Viewer (`VIEWER`) | Scrum, Kanban | Can look, but not change anything |

The creator of a project becomes its Project Manager. People who are added later start as Members.

## Who can do what

| Action | Project Manager | Product Owner | Scrum Master | Member | Viewer | Workspace admin* |
| --- | --- | --- | --- | --- | --- | --- |
| See the project and its members | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| See tasks, sprints, reports and other work | ✓ | ✓ | ✓ | ✓ | ✓ | |
| Create, edit and delete tasks | ✓ | ✓ | ✓ | ✓ | | |
| Comment and chat | ✓ | ✓ | ✓ | ✓ | | |
| Log time | ✓ | ✓ | ✓ | ✓ | | |
| Order the backlog | | ✓ | | | | |
| Plan, start and close sprints | | | ✓ | | | |
| Cancel a sprint | ✓ | ✓ | | | | |
| Run retrospectives | ✓ | ✓ | ✓ | | | |
| Manage milestones | ✓ | ✓ | | | | |
| Edit the charter | ✓ | ✓ | | | | |
| See everyone's logged time | ✓ | ✓ | ✓ | | | |
| Plan allocations | ✓ | | | | | ✓ |
| Change settings, people, roles and board columns | ✓ | | | | | ✓ |
| Connect GitHub or Slack | ✓ | | | | | ✓ |
| Complete or archive the project | ✓ | | | | | ✓ |
| Delete other people's comments, messages and files | ✓ | | | | | |

\* What a workspace admin can do in every project, even without being in it. An admin who should also see the work must be added to the project.

For example, a Project Manager who also needs to start sprints adds the Scrum Master role to themselves.

## Rules and limits

- A workspace always has at least one admin, and a project always has at least one Project Manager.
- Every project member has at least one role.
- Viewer can't be combined with another role.
- Product Owner and Scrum Master exist only in Scrum projects.
- Setting a member's roles replaces all their earlier roles in that project.
- A member who becomes a Viewer loses their allocations, because Viewers can't be allocated.
- Which role has which permission is fixed and can't be configured.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `PATCH /api/v1/workspaces/{workspaceId}/members/{userId}` | Change a member's workspace role |
| `PUT /api/v1/projects/{projectId}/members/{userId}/roles` | Set a member's project roles |
| `GET /api/v1/projects/{projectId}` | Shows the person's own `roles` and `permissions` in the project |

Example: make someone Product Owner and Scrum Master.

```http
PUT /api/v1/projects/21/members/7/roles
Content-Type: application/json

{
  "roles": ["PRODUCT_OWNER", "SCRUM_MASTER"]
}
```

A client should show or hide buttons by checking `permissions`, not `roles`. The backend checks every request again either way.

All fields are in the [workspaces reference](reference/api/workspaces.md) and the [projects reference](reference/api/projects.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `INVALID_PROJECT_ROLES` | No role was chosen, Viewer was combined with another role, or the project's template does not have the role. |
| 403 | `ACCESS_DENIED` | The person can see the project or workspace, but their role does not allow this action. |
| 404 | `RESOURCE_NOT_FOUND` | The project, workspace or member does not exist, or the person can't see it. |
| 409 | `LAST_WORKSPACE_ADMIN` | The workspace would be left without an admin. |
| 409 | `LAST_PROJECT_MANAGER` | The project would be left without a Project Manager. |

**403 or 404?** Someone who can't see a project gets 404, so they don't learn that it exists. Someone who can see it but may not do the action gets 403.

## For developers

### Full permission table

The code checks these permissions. PM, PO and SM stand for Project Manager, Product Owner and Scrum Master.

| Permission | PM | PO | SM | Member | Viewer | Workspace admin |
| --- | --- | --- | --- | --- | --- | --- |
| `VIEW_PROJECT` | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| `VIEW_WORK` | ✓ | ✓ | ✓ | ✓ | ✓ | |
| `EDIT_SETTINGS` | ✓ | | | | | ✓ |
| `ARCHIVE_PROJECT` | ✓ | | | | | ✓ |
| `MANAGE_MEMBERS` | ✓ | | | | | ✓ |
| `MANAGE_ROLES` | ✓ | | | | | ✓ |
| `CONFIGURE_BOARD` | ✓ | | | | | ✓ |
| `MANAGE_BACKLOG` | | ✓ | | | | |
| `MANAGE_SPRINTS` | | | ✓ | | | |
| `CANCEL_SPRINTS` | ✓ | ✓ | | | | |
| `EDIT_TASKS` | ✓ | ✓ | ✓ | ✓ | | |
| `COMMENT` | ✓ | ✓ | ✓ | ✓ | | |
| `MODERATE_COMMENTS` | ✓ | | | | | |
| `EDIT_CHARTER` | ✓ | ✓ | | | | |
| `LOG_TIME` | ✓ | ✓ | ✓ | ✓ | | |
| `TIME_VIEW_ALL` | ✓ | ✓ | ✓ | | | |
| `RETRO_MANAGE` | ✓ | ✓ | ✓ | | | |
| `RETRO_CONTRIBUTE` | ✓ | ✓ | ✓ | ✓ | | |
| `DEPENDENCY_MANAGE` | ✓ | ✓ | ✓ | ✓ | | |
| `MILESTONE_MANAGE` | ✓ | ✓ | | | | |
| `MILESTONE_LINK` | ✓ | ✓ | ✓ | ✓ | | |
| `ALLOCATION_MANAGE` | ✓ | | | | | ✓ |
| `ALLOCATION_VIEW_ALL` | ✓ | ✓ | ✓ | | | |
| `ALLOCATION_VIEW_OWN` | ✓ | ✓ | ✓ | ✓ | | |
| `INTEGRATION_MANAGE` | ✓ | | | | | ✓ |
| `CALENDAR_FEED` | ✓ | ✓ | ✓ | ✓ | | |

### In the code

- **Where the table is:** [ProjectRole](../src/main/java/team/sprintory_backend/project/models/ProjectRole.java) lists each role's permissions, and [ProjectPermission](../src/main/java/team/sprintory_backend/project/models/ProjectPermission.java) holds the workspace admin's set. [ProjectTemplate](../src/main/java/team/sprintory_backend/project/models/ProjectTemplate.java) decides which roles a project offers.
- **Checking a permission:** call [ProjectAccess](../src/main/java/team/sprintory_backend/project/services/ProjectAccess.java), and never compare role names:

  | Method | Refuses with |
  | --- | --- |
  | `requireVisible` | 404 when the person can't see the project |
  | `require` | also 403 without the permission |
  | `requireMember` | as `require`, but 404 for a workspace admin who is not in the project |
  | `requireActive` | also 409 when the project or workspace is read-only |

- **Workspace checks** go through [WorkspaceAccess](../src/main/java/team/sprintory_backend/workspace/services/WorkspaceAccess.java).
- **Roles are read on every request.** Login tokens contain no roles, so a role change works immediately and Spring's `hasRole` never matches.
- **Locking:** the "at least one admin" and "at least one Project Manager" checks run while the workspace or project row is locked.
- **Adding a role** needs a database migration, because the allowed values are also checked there. Adding a permission needs only code and tests.

**Related guides:** [Workspaces](workspaces-docs.md) · [Projects](projects-docs.md) · [API conventions](api-conventions.md) · [Architecture](architecture.md)
