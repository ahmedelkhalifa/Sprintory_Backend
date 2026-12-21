# Workspaces and invitations

## Scope and permissions
A workspace is the tenant boundary. The creator becomes WORKSPACE_ADMIN; ordinary invitees join as WORKSPACE_MEMBER. WorkspaceAccess centralizes membership and admin checks. Non-members receive 404; visible members without administrative permission receive 403. Mutations of archived workspaces are refused; archive/restore and deletion have their own rules.

Workspace listings expose the caller's memberships. Workspace slugs are URL identifiers, not authorization proofs. Creation/renaming use unique slugs; membership rows carry workspace roles. Invite by email with a purpose-specific random token whose hash is stored; the invite link expires (default seven days). The public lookup endpoint reveals the invitation's limited metadata without a login. Acceptance verifies the authenticated user's email. Replacing an invitation invalidates the previous one; never expose tokens in audit history.

## Lifecycle and removing people
Archive makes the workspace read-only, restore allows normal use, permanent deletion has an archived-state prerequisite. Keep at least one workspace admin under the workspace row lock. Removal/leave is not a cascade from the workspace_members row alone: the service deletes associated team/project memberships, clears task assignees/watchers, ends/removes allocations and revokes member-scoped features. Cascading member foreign keys clean up personal assistant data and chat cursors. Test revocation through REST, search, live streams and integration feeds.

Before adding a new workspace-member data type, identify every membership-removal path, database constraint, and appropriate authorization check.

## Implementation reference

- REST: [Workspaces](reference/api/workspaces.md).
- [workspace DTOs and enums](reference/dto/workspace.md).
- [WorkspaceService](../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java).
- [WorkspaceAccess](../src/main/java/team/sprintory_backend/workspace/services/WorkspaceAccess.java).
- [InvitationService](../src/main/java/team/sprintory_backend/workspace/services/InvitationService.java).
- Related: [roles-docs](roles-docs.md), [teams-docs](teams-docs.md), [projects-docs](projects-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
