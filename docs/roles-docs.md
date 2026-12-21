# Authorization, roles and lifecycle gates

Workspace membership carries WORKSPACE_ADMIN or WORKSPACE_MEMBER; user accounts themselves have no global role. WorkspaceAccess.requireMember/requireAdmin enforce visibility and management, active variants reject archived workspaces. ProjectAccess.requireVisible requires a project member or the project's workspace admin. Its require method enforces an effective ProjectPermission, requireMember additionally requires actual project membership (404 when absent), and requireActive checks project/workspace writeability. Some modules have their own membership/owner-specific gates; check each guide and service. Visible but forbidden returns 403, missing/invisible 404. Completed/archived projects and archived workspaces normally reject writes with 409.

The matrix below is extracted from ProjectRole and ProjectPermission.WORKSPACE_ADMIN at the documented revision. Permissions union across project roles, and the admin supplement is added for workspace admins. Viewer cannot be combined. Scrum offers all roles; Kanban offers PROJECT_MANAGER, MEMBER and VIEWER. MEMBER is displayed as Developer in Scrum. A workspace admin who is not a member does not gain VIEW_WORK or private work/report/chat/assistant access. For example, CONFIGURE_BOARD permits reading column metadata even without work permissions; ALLOCATION_MANAGE permits allocation administration, not the team workload view. Ownership, actual membership, template, lifecycle and resource-scoped checks still apply.

## Permission matrix

| ProjectPermission | PM | PO | SM | Member | Viewer | Workspace admin supplement |
| --- | --- | --- | --- | --- | --- | --- |
| VIEW_PROJECT | Yes | Yes | Yes | Yes | Yes | Yes |
| VIEW_WORK | Yes | Yes | Yes | Yes | Yes | — |
| EDIT_SETTINGS | Yes | — | — | — | — | Yes |
| ARCHIVE_PROJECT | Yes | — | — | — | — | Yes |
| MANAGE_MEMBERS | Yes | — | — | — | — | Yes |
| MANAGE_ROLES | Yes | — | — | — | — | Yes |
| CONFIGURE_BOARD | Yes | — | — | — | — | Yes |
| MANAGE_BACKLOG | — | Yes | — | — | — | — |
| MANAGE_SPRINTS | — | — | Yes | — | — | — |
| CANCEL_SPRINTS | Yes | Yes | — | — | — | — |
| EDIT_TASKS | Yes | Yes | Yes | Yes | — | — |
| COMMENT | Yes | Yes | Yes | Yes | — | — |
| MODERATE_COMMENTS | Yes | — | — | — | — | — |
| EDIT_CHARTER | Yes | Yes | — | — | — | — |
| LOG_TIME | Yes | Yes | Yes | Yes | — | — |
| TIME_VIEW_ALL | Yes | Yes | Yes | — | — | — |
| RETRO_MANAGE | Yes | Yes | Yes | — | — | — |
| RETRO_CONTRIBUTE | Yes | Yes | Yes | Yes | — | — |
| DEPENDENCY_MANAGE | Yes | Yes | Yes | Yes | — | — |
| MILESTONE_MANAGE | Yes | Yes | — | — | — | — |
| MILESTONE_LINK | Yes | Yes | Yes | Yes | — | — |
| ALLOCATION_MANAGE | Yes | — | — | — | — | Yes |
| ALLOCATION_VIEW_ALL | Yes | Yes | Yes | — | — | — |
| ALLOCATION_VIEW_OWN | Yes | Yes | Yes | Yes | — | — |
| INTEGRATION_MANAGE | Yes | — | — | — | — | Yes |
| CALENDAR_FEED | Yes | Yes | Yes | Yes | — | — |

## Membership changes
Protect the last workspace admin and last project manager under row locks. Add project members only from the same workspace; validate role combinations against the project template. Removing a member or role eligibility cleans up affected assignees, watchers, allocations and calendar feeds; membership foreign keys also remove assistant dismissals/conversations/proposals and chat read state. Never rely on frontend visibility or JWT role claims; permissions are looked up at request time.

Source: [ProjectRole](../src/main/java/team/sprintory_backend/project/models/ProjectRole.java), [ProjectPermission](../src/main/java/team/sprintory_backend/project/models/ProjectPermission.java), [ProjectTemplate](../src/main/java/team/sprintory_backend/project/models/ProjectTemplate.java), [ProjectAccess](../src/main/java/team/sprintory_backend/project/services/ProjectAccess.java), [WorkspaceAccess](../src/main/java/team/sprintory_backend/workspace/services/WorkspaceAccess.java). [Security architecture](architecture.md) · [workspace guide](workspaces-docs.md) · [project lifecycle](project-lifecycle-docs.md).
