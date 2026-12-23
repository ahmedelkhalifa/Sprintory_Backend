# Sprintory — Roles and permissions contract (R03)

**Status:** role permissions and service rules implemented; the three role-management HTTP endpoints, request DTOs and caller-specific response fields are implemented. See [§3 Endpoints](#3-endpoints) and [§10 Implementation status](#10-implementation-status).
**Applies to:** workspace roles on `workspace_members`, project roles on `project_members`, and every permission check inside a project.
**Related:** [Workspaces](./workspaces-docs.md), [Projects](./projects-docs.md), [Board configuration](./board-docs.md), [Teams](./teams-docs.md), [API and Git Conventions](./api-conventions.md) (error shape §4, private projects §5), [Audit log](./audit-log-docs.md), [Requirements](./requirements.md) R03, R04, R38.
**Audit log:** workspace role changes and project role changes write an entry to the workspace's audit log, with the old and new role(s) ([audit-log-docs.md §4](./audit-log-docs.md#4-action-catalogue)). Reading the log needs the workspace admin role, not a project permission.

This document is the single reference for who may do what in Sprintory. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

- **Two levels of roles.** A person has **one role per workspace** (Admin or Member) and **one or more roles per project**. They can hold different roles in different workspaces and projects.
- **Roles grant permissions; code checks permissions.** Every check inside a project asks "does this person have permission X here?", never "is this person a Scrum Master?". Which role grants which permission is defined once, in the matrix (§2).
- **Roles combine.** A person's permissions in a project are everything all their roles in that project allow together.
- **Project Manager, Product Owner and Scrum Master include every Member permission**, so they can work on tasks too.
- **The template decides the roles on offer.** Scrum projects offer all five project roles; Kanban projects offer Project Manager, Member and Viewer.
- **There is always someone in charge.** A workspace always keeps at least one Admin; a project always keeps at least one Project Manager.
- **Users have no global role** (decided 23 Oct 2026). Logins carry no authorities, so `hasRole(...)` checks never match; roles are checked in the services.

### Workspace roles

| Role | Purpose |
| --- | --- |
| `WORKSPACE_ADMIN` | Manages the workspace: members and their roles, invitations, teams, settings. Can manage every project of the workspace (§2, last column). |
| `WORKSPACE_MEMBER` | Belongs to the workspace, can create projects and be added to projects and teams. |

The creator of a workspace is its first admin; people who accept an invitation join as members.

### Project roles

| Role (API value) | Shown as | Templates | Purpose |
| --- | --- | --- | --- |
| `PROJECT_MANAGER` | Project Manager | Scrum, Kanban | Manages the project: settings, members, project roles, archiving, board |
| `PRODUCT_OWNER` | Product Owner | Scrum | Owns and orders the product backlog |
| `SCRUM_MASTER` | Scrum Master | Scrum | Plans, starts and closes sprints |
| `MEMBER` | **Developer** in Scrum, **Member** in Kanban | Scrum, Kanban | Creates and works on tasks, comments, logs time |
| `VIEWER` | Viewer | Scrum, Kanban | Read-only access to the project |

- `MEMBER` is **one value** with two display names. The API always sends `MEMBER`; the frontend shows "Developer" when the project's `template` is `SCRUM`.
- **Viewer cannot be combined** with any other role.
- The creator of a project becomes its `PROJECT_MANAGER`. People added to a project, one by one or through a team, get `MEMBER`.

---

## 2. Permission matrix

| Permission | What it allows | Feature | PM | PO | SM | Member | Viewer | WS Admin |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `VIEW_PROJECT` | See the project and its member list | R02 | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| `VIEW_WORK` | See tasks, comments, attachments, sprints, reports | Story 7 | ✓ | ✓ | ✓ | ✓ | ✓ | |
| `EDIT_SETTINGS` | Edit name, description and other settings; manage chat channels when a project member | Story 8 | ✓ | | | | | ✓ |
| `ARCHIVE_PROJECT` | Complete and archive the project | R30 | ✓ | | | | | ✓ |
| `MANAGE_MEMBERS` | Add people or a team, remove people | R02 | ✓ | | | | | ✓ |
| `MANAGE_ROLES` | Change members' project roles | R03 | ✓ | | | | | ✓ |
| `CONFIGURE_BOARD` | Board columns, categories and WIP limits | R16 / PMP-125 | ✓ | | | | | ✓ |
| `MANAGE_BACKLOG` | Order and prioritize the backlog | R13 | | ✓ | | | | |
| `MANAGE_SPRINTS` | Plan, start and close sprints | R14, R15 | | | ✓ | | | |
| `CANCEL_SPRINTS` | Cancel an active sprint whose goal became obsolete | R15 / PMP-41 | ✓ | ✓ | | | | |
| `EDIT_TASKS` | Create, edit and delete tasks | Story 9 | ✓ | ✓ | ✓ | ✓ | | |
| `COMMENT` | Comment on tasks; edit and delete own comments | R10 | ✓ | ✓ | ✓ | ✓ | | |
| `MODERATE_COMMENTS` | Delete anyone's comment, chat message or attachment (never edit it) | R10 / PMP-133, R25 / PMP-141 | ✓ | | | | | |
| `EDIT_CHARTER` | Edit charter goals, scope and stakeholders | R08 / PMP-116 | ✓ | ✓ | | | | |
| `DEPENDENCY_MANAGE` | Add/remove task dependencies | PMP-45 | ✓ | ✓ | ✓ | ✓ | | |
| `LOG_TIME` | Log time and edit/delete only own entries (PMP-49) | R19 | ✓ | ✓ | ✓ | ✓ | | |
| `TIME_VIEW_ALL` | Read all time entries inside the project (PMP-50) | R19 | ✓ | ✓ | ✓ | | | |
| `RETRO_MANAGE` | Open a sprint retrospective, add action items, close it, delete anyone's card | R31 / PMP-44 | ✓ | ✓ | ✓ | | | |
| `RETRO_CONTRIBUTE` | Add, edit and delete own retrospective cards; vote | R31 / PMP-44 | ✓ | ✓ | ✓ | ✓ | | |
| `MILESTONE_MANAGE` | Create, edit, delete and restore milestones | R12 / PMP-46 | ✓ | ✓ | | | | |
| `MILESTONE_LINK` | Link tasks to a milestone and unlink them | R12 / PMP-46 | ✓ | ✓ | ✓ | ✓ | | |
| `ALLOCATION_MANAGE` | Create, edit and delete allocations; sees every allocation of the project | R20 / PMP-52 | ✓ | | | | | ✓ |
| `ALLOCATION_VIEW_ALL` | See every allocation of the project, read-only | R20 / PMP-52 | ✓ | ✓ | ✓ | | | |
| `ALLOCATION_VIEW_OWN` | See one's own allocations; only holders can be allocated | R20 / PMP-52 | ✓ | ✓ | ✓ | ✓ | | |
| `INTEGRATION_MANAGE` | Connect and disconnect GitHub repositories; switch auto-move on merge | R28 / PMP-58 | ✓ | | | | | ✓ |
| `CALENDAR_FEED` | Create, regenerate and delete one's own calendar feed of the project | R28 / PMP-58 | ✓ | ✓ | ✓ | ✓ | | |

- **WS Admin** is what a workspace admin gets in **every** project of their workspace, whether or not they are a member of it. They manage the project but **do not see its work** unless they are a member (story 7). An admin who is also a project member gets the admin column plus their project roles combined.
- **Strict Scrum roles:** only the Product Owner orders the backlog and only the Scrum Master runs sprints (plan, start, close). A Project Manager who should do either gives themselves that role too.
- **Cancelling a sprint** (PMP-41) is the Product Owner's call, with the Project Manager as an override; the Scrum Master, Developers and Viewers get `403`, through the UI and the API. Workspace admins who are not members cannot cancel either.
- **Enforced today:** the R02 and R03 permissions, `VIEW_WORK` (tasks/history and normal board reads), `EDIT_SETTINGS` (`PATCH /projects/{id}`), `CONFIGURE_BOARD` (PMP-125 board mutations and admin configuration read), `EDIT_TASKS` (task create, edit, delete, board moves), `MANAGE_BACKLOG` (backlog reordering), `MANAGE_SPRINTS` and `CANCEL_SPRINTS` (sprints, see [sprints-docs.md](./sprints-docs.md)), and from PMP-133 `COMMENT` and `MODERATE_COMMENTS` (comments). See [board-docs.md](./board-docs.md), [tasks-docs.md](./tasks-docs.md) and [comments-docs.md](./comments-docs.md). The charter uses `EDIT_CHARTER` (PMP-116, see [project-charter-docs.md](./project-charter-docs.md)). Attachments (PMP-141) use `VIEW_WORK` to list and download, `EDIT_TASKS` to upload and delete one's own, and `MODERATE_COMMENTS` to delete anyone's (see [attachments-docs.md](./attachments-docs.md)). Sprint retrospectives (PMP-44) use `VIEW_WORK` to read, `RETRO_CONTRIBUTE` for cards and votes, and `RETRO_MANAGE` to open, add action items, close and delete anyone's card (see [retrospectives-docs.md](./retrospectives-docs.md)). An action item is created as a task by the task code, which also checks `EDIT_TASKS`, so every role with `RETRO_MANAGE` must keep `EDIT_TASKS`. Milestones (PMP-46) use `VIEW_WORK` to read, `MILESTONE_MANAGE` to create, edit, delete and restore, and `MILESTONE_LINK` to link and unlink tasks (see [milestones-docs.md](./milestones-docs.md); contract written, code in progress). Allocations (PMP-52) use `ALLOCATION_MANAGE` to create, edit and delete, `ALLOCATION_VIEW_ALL` or `ALLOCATION_MANAGE` to see everyone's, and `ALLOCATION_VIEW_OWN` to see one's own; only `ALLOCATION_VIEW_OWN` holders can be allocated, and `ALLOCATION_MANAGE` is the one project-work permission that workspace admins hold in every project (see [allocations-docs.md](./allocations-docs.md); contract written, code in progress). The burndown and velocity charts (PMP-42) need only `VIEW_WORK`, Viewers included (see [burndown-docs.md](./burndown-docs.md); contract written, code in progress). GitHub and calendar integrations (PMP-58) use `INTEGRATION_MANAGE` to connect and disconnect repositories and switch auto-move (workspace admins hold it in every project), `VIEW_WORK` to see a task's GitHub links, and `CALENDAR_FEED` for one's own project feed; the personal feed needs no project permission (see [integrations-docs.md](./integrations-docs.md); contract written, code in progress). The others are defined ahead of their features; each feature checks its permission when it is built.
- The matrix is fixed in code (`ProjectRole`), not configurable per workspace.

### Examples

| Person | Can | Cannot |
| --- | --- | --- |
| Scrum Master in project A, Viewer in project B | start sprints in A | edit tasks in B |
| Product Owner + Scrum Master | order the backlog **and** start a sprint | change roles |
| Product Owner | create and edit tasks | start a sprint |
| Developer only | create and edit tasks | start or close a sprint |
| Viewer only | see the project and its work | create, edit or delete a task, comment |
| Workspace admin, not in the project | add people, change roles, edit settings, configure/read board columns, allocate people | see the project's tasks or task status history |

---

Project chat channels: actual project membership is always required. `VIEW_WORK` reads, `COMMENT` posts/edits own messages, `MODERATE_COMMENTS` deletes others' messages, and `EDIT_SETTINGS` manages channel names/archive/restore. See [project-chat-docs.md](./project-chat-docs.md).

## 3. Endpoints

All paths are under `/api/v1`. The authenticated user is taken from the access-token cookie, not supplied in the body. Controllers delegate authorization and last-admin/last-manager checks to the existing services.

| Action | Endpoint | Request | Response | Service |
| --- | --- | --- | --- | --- |
| Change a member's workspace role | `PATCH /workspaces/{workspaceId}/members/{userId}` | `{ "role": "WORKSPACE_ADMIN" }` | `200 WorkspaceMemberResponse` | `WorkspaceService.changeRole` |
| Remove a member, or leave (own `userId`) | `DELETE /workspaces/{workspaceId}/members/{userId}` | none | `204`, no body | `WorkspaceService.removeMember` |
| Replace a member's project roles | `PUT /projects/{projectId}/members/{userId}/roles` | `{ "roles": ["PRODUCT_OWNER", "SCRUM_MASTER"] }` | `200 ProjectMemberResponse` | `ProjectService.setRoles` |

- `ChangeWorkspaceRoleRequest.role` is required and must be `WORKSPACE_ADMIN` or `WORKSPACE_MEMBER`.
- `SetProjectRolesRequest.roles` is required and contains valid project-role enum values. An **empty array** reaches the service and returns `400 INVALID_PROJECT_ROLES`; the service also enforces the template and Viewer restrictions in §4.3.
- `ProjectMemberResponse` includes `roles` alongside the member's `userId`, `firstName`, `lastName`, and `email`.
- All `ProjectResponse` objects (create, list, get) include `template`, the **caller's own** `roles`, and their effective `permissions` under that project. For workspace admins who are not project members, `roles` is `[]`, but `permissions` contains the workspace-admin grants. Never use the target member's roles in these fields.

Example project response for a Scrum Master who is also Product Owner:

```json
{
  "id": 21,
  "workspaceId": 3,
  "name": "Mobile App",
  "template": "SCRUM",
  "roles": ["PRODUCT_OWNER", "SCRUM_MASTER"],
  "permissions": ["VIEW_PROJECT", "VIEW_WORK", "MANAGE_BACKLOG", "MANAGE_SPRINTS", "CANCEL_SPRINTS", "EDIT_TASKS", "COMMENT", "EDIT_CHARTER", "LOG_TIME", "TIME_VIEW_ALL", "RETRO_MANAGE", "RETRO_CONTRIBUTE", "DEPENDENCY_MANAGE", "MILESTONE_MANAGE", "MILESTONE_LINK", "ALLOCATION_VIEW_ALL", "ALLOCATION_VIEW_OWN"]
}
```

Project membership endpoints already exist and are documented in [projects-docs.md](./projects-docs.md); story 6 changes who may call them (§4).

---

## 4. Rules

### 4.1 Workspace roles

| Rule | Result |
| --- | --- |
| Only an admin changes workspace roles, and only in an active workspace | otherwise `403`, or `409 WORKSPACE_ARCHIVED` |
| The person must be a member of the workspace | otherwise `404` "Member not found." |
| Demoting the **last admin**, oneself included | refused, `409 LAST_WORKSPACE_ADMIN` |
| Demoting an admin while another admin remains, oneself included | allowed |
| Giving someone the role they already have | allowed, changes nothing |

### 4.2 Removing a member and leaving

- An **admin** may remove anyone from the workspace. A **member** may remove only themselves, which is leaving. Anything else is `403`.
- The workspace must be active (`409 WORKSPACE_ARCHIVED`).
- Refused when the person is:
  - the **last admin** → `409 LAST_WORKSPACE_ADMIN`
  - the **only Project Manager** of one or more projects of the workspace → `409 LAST_PROJECT_MANAGER`, and the message names those projects. Someone else must be made Project Manager there first.
  - The only Scrum Master, Product Owner or Developer of a project **may** leave; the project simply has no one in that role until it is given again.
- Otherwise the person is removed from **every team and every project of this workspace**, with their project roles, unassigned from the tasks of those projects, and then removed from the workspace. Their memberships and assignments in other workspaces do not change.
- Pending invitations are not touched. Inviting the person again works as usual; they come back as a member with no teams, projects or roles.

### 4.3 Project roles

| Rule | Result |
| --- | --- |
| Only someone with `MANAGE_ROLES` changes roles: the project's Project Managers and the workspace's admins | a project member without it gets `403`; someone who cannot see the project gets `404` "Project not found." |
| The workspace must be active | otherwise `409 WORKSPACE_ARCHIVED` |
| The person must be a member of the project | otherwise `404` "Project member not found." |
| The new set replaces the old one completely | one call assigns, changes and removes |
| The set is empty | refused, `400 INVALID_PROJECT_ROLES` "A member must have at least one role." |
| Viewer together with another role | refused, `400 INVALID_PROJECT_ROLES` "Viewer cannot be combined with other roles." |
| A role the template does not offer, e.g. Scrum Master in Kanban | refused, `400 INVALID_PROJECT_ROLES` "Scrum Master is not available in Kanban projects." |
| Taking Project Manager away from the **last** Project Manager, oneself included | refused, `409 LAST_PROJECT_MANAGER` |

### 4.4 Project membership (changed by story 6)

- Adding people, adding a team and removing people need `MANAGE_MEMBERS`: **a project's Project Manager can now do it**, not only workspace admins.
- New project members get `MEMBER`. People already in the project keep their roles.
- Removing the **last Project Manager** from a project is refused with `409 LAST_PROJECT_MANAGER`. Anyone else can be removed.

### 4.5 Concurrency

The "at least one" rules are checked while holding a database lock:

- Workspace role changes and removals lock the workspace, so two admins demoting each other at the same moment cannot leave it without an admin.
- Project role changes and removals lock the project, so two Project Managers stepping down at the same moment cannot leave it without one.
- Removing someone from a workspace also locks the projects they manage, so that removal and a Project Manager stepping down cannot both pass.

The second request waits for the first and then sees the updated state.

---

## 5. Errors

Every error uses the shared shape from [API conventions §4](./api-conventions.md#4-standard-error-responses). **The frontend should branch on `code`, not on `message`.**

| Code | Status | Message | When |
| --- | --- | --- | --- |
| `LAST_WORKSPACE_ADMIN` | 409 | A workspace must have at least one admin. | Demoting or removing the last admin, or the last admin leaving |
| `LAST_PROJECT_MANAGER` | 409 | A project must have at least one Project Manager. | Taking the role from, or removing, a project's last Project Manager |
| `LAST_PROJECT_MANAGER` | 409 | A project must have at least one Project Manager. Assign another one first in: Mobile App, Website. | Removing from the workspace someone who is the only Project Manager of the named projects |
| `INVALID_PROJECT_ROLES` | 400 | A member must have at least one role. | Empty role set |
| `INVALID_PROJECT_ROLES` | 400 | Viewer cannot be combined with other roles. | Viewer plus another role |
| `INVALID_PROJECT_ROLES` | 400 | {Role} is not available in {Template} projects. | e.g. "Product Owner is not available in Kanban projects." |
| `ACCESS_DENIED` | 403 | You do not have access to this resource. | Missing permission, or a member trying to remove someone else |
| `RESOURCE_NOT_FOUND` | 404 | Member not found. | The workspace member to change or remove does not exist |
| `RESOURCE_NOT_FOUND` | 404 | Project member not found. | The project member whose roles are being set does not exist |
| `RESOURCE_NOT_FOUND` | 404 | Project not found. / Workspace not found. | The caller cannot see the project or workspace |
| `WORKSPACE_ARCHIVED` | 409 | This workspace is archived. Restore it to make changes. | Any role change or removal in an archived workspace |

---

## 6. Data model

| Table | Columns | Constraints |
| --- | --- | --- |
| `workspace_members` | `role` (`WORKSPACE_ADMIN` / `WORKSPACE_MEMBER`) | check constraint; unchanged since R02 |
| `projects` | `template` (`SCRUM` / `KANBAN`) | not null, check constraint, never updated |
| `project_member_roles` | `project_member_id`, `role` | primary key (`project_member_id`, `role`); FK to `project_members` `on delete cascade`; check constraint on the five roles |

- Migration: `V3__project_roles.sql`. Existing projects became `SCRUM`. Existing members became `MEMBER`, and each project's creator `PROJECT_MANAGER`.
- Role rows go with their member row through the database cascade: removing someone from a project, deleting the project, deleting the workspace, or deleting the user.
- **Leaving a workspace is not a cascade.** It deletes only the `workspace_members` row, which team and project rows do not reference, so the service deletes the person's team and project rows of that workspace explicitly.
- **Adding a role or permission:** a new `ProjectRole` value needs a migration that changes `ck_project_member_roles_role`. A new `ProjectPermission` needs only code, plus the matrix test and §2 here.

### In code

| Class | Purpose |
| --- | --- |
| `project/models/ProjectPermission` | The permissions (rows of §2) and the `WORKSPACE_ADMIN` set |
| `project/models/ProjectRole` | The project roles, each with its permissions; `permissionsOf(roles)` combines them |
| `project/models/ProjectTemplate` | `SCRUM` / `KANBAN` and the roles each offers |
| `project/services/ProjectAccess` | `requireVisible` (404), `require(…, permission)` (403), `requireActive(…, permission)` (409). **Every check inside a project goes through here.** |
| `project/services/ProjectAccessResult` | The project, the caller's memberships and their effective permissions |
| `workspace/services/WorkspaceAccess` | Workspace-level checks, unchanged |

A later feature checks its permission with one line, for example `projectAccess.requireActive(projectId, user, ProjectPermission.MANAGE_SPRINTS)`.

---

## 7. Frontend notes

- **Hide controls by permission, not by role.** Once the project response carries `permissions`, show "Start sprint" only when it contains `MANAGE_SPRINTS`, the edit controls only with `EDIT_TASKS`, and so on. Hiding is for usability; the backend refuses either way.
- **Role picker:** offer the roles of the project's `template` (§1). Grey out Viewer combinations, and show `MEMBER` as "Developer" in Scrum projects.
- **Leave workspace:** call the remove endpoint with the user's own id. On `409 LAST_PROJECT_MANAGER`, show the message: it names the projects that need another Project Manager first.
- **Create project:** `template` is now required (`"SCRUM"` or `"KANBAN"`), see [projects-docs.md §3.1](./projects-docs.md#31-create-a-project).

---

## 8. What the API reveals

| Situation | Reveals |
| --- | --- |
| Changing roles in a project the caller cannot see | Nothing: the same `404` as a missing project |
| `404` "Member not found." / "Project member not found." | Only to someone who may manage that workspace or project, and only whether the person is a member of it |
| `409 LAST_PROJECT_MANAGER` on removal | Project names, only to an admin or to the person leaving, both of whom can already see those projects |

---

## 9. Known limitations

- The role-management endpoints and DTO response fields are implemented (§3); HTTP-to-database integration tests remain pending.
- **No audit log of role changes** yet; R05 (sprint 2) adds it.
- **A project whose creator had left before V3** has no Project Manager. A workspace admin can assign one.

---

## 10. Implementation status

As of 24 Oct 2026, on branch `features/roles`:

| Part | Status |
| --- | --- |
| `ProjectPermission`, `ProjectRole` (matrix), `ProjectTemplate` | Implemented; PMP-125 grants `CONFIGURE_BOARD` to workspace Admin and retains it for PM |
| `Project.template`, required on create | Implemented |
| `ProjectMember.roles`, `project_member_roles` table | Implemented |
| `ProjectAccess` and `ProjectAccessResult` | Implemented |
| `ProjectService`: creator becomes PM, new members get Member, `MANAGE_MEMBERS` for membership, last-PM rule, `setRoles` | Implemented |
| `WorkspaceService`: `changeRole`, `removeMember` (remove and leave) | Implemented |
| Error codes `LAST_WORKSPACE_ADMIN`, `LAST_PROJECT_MANAGER`, `INVALID_PROJECT_ROLES` | Implemented |
| `V3__project_roles.sql` | Written, **not yet run against PostgreSQL** |
| Unit tests: `ProjectRoleTest` (14), `ProjectTemplateTest` (4), `ProjectAccessTest` (11), `ProjectServiceTest` (42), `WorkspaceServiceTest` (40), `ExceptionHandlerTest` (8) | Implemented, all passing |
| Database tests against PostgreSQL for the new queries, locks and cascades | Pending |
| Three R03 endpoints, request DTOs, project response roles/template/permissions, controller and DTO tests | Implemented; Maven verification required |

---

## 11. Decisions

| Date | Decision |
| --- | --- |
| 24 Oct 2026 | Code checks permissions, not roles. The matrix is fixed in `ProjectRole`, not configurable. |
| 24 Oct 2026 | Story 6 adds only the project `template` (immutable), because the roles on offer depend on it. Story 8 adds key, board and settings. |
| 24 Oct 2026 | Strict Scrum roles: only the Product Owner orders the backlog, only the Scrum Master runs sprints. |
| 24 Oct 2026 | Viewer cannot be combined with other roles. |
| 24 Oct 2026 | Member and Developer are one value, `MEMBER`; the frontend shows "Developer" in Scrum. |
| 24 Oct 2026 | A member's project roles are replaced as a whole set. |
| 24 Oct 2026 | Project creators become Project Manager; people added to a project get Member. |
| 1 Nov 2026 | `CONFIGURE_BOARD` is for Project Managers and workspace Admins; board reads for admins expose configuration/counts, not task details. Member and Viewer cannot mutate board columns. |
| 24 Oct 2026 | Project Managers manage their project's members and roles, as do workspace admins. Workspace admins do not see project work unless they are members. |
| 24 Oct 2026 | Members may leave a workspace. The last admin cannot leave, and the only Project Manager of a project cannot leave until replaced. Other sole role holders may. |
| 24 Oct 2026 | Leaving or being removed takes the person out of the workspace's teams and projects. |
| 24 Oct 2026 | "At least one" rules are checked under a database row lock. |
| 24 Oct 2026 | Controllers and DTOs for story 6 are built by the other developer, against §3. |
| 4 Nov 2026 | `MODERATE_COMMENTS` is a separate permission, held only by the Project Manager: it deletes anyone's comment but never edits it. Workspace admins do not get it (they do not see project work). Attachment and chat moderation may reuse it. |