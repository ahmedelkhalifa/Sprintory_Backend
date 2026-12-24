# Workspaces and invitations

## Overview

A workspace is the home of one organization or group in Sprintory. Its people, [teams](teams-docs.md) and [projects](projects-docs.md) all live inside it, separate from every other workspace.

Anyone with an account can create a workspace and becomes its admin. Other people join by invitation only. One person can belong to several workspaces and have a different role in each.

Workspaces are private. To someone who is not a member, a workspace looks as if it did not exist.

## Who can do what

| Action | Who |
| --- | --- |
| Create a workspace | Anyone with an account |
| See the workspace and its members | Every workspace member |
| Leave the workspace | Every workspace member |
| Create a project | Every workspace member |
| Invite people, remove people, change their workspace role | Workspace admin |
| Rename, archive, restore or delete the workspace | Workspace admin |
| Manage teams | Workspace admin |

A workspace admin also manages every project in the workspace, but sees a project's tasks only as a member of that project. See [roles and permissions](roles-docs.md).

## How it works

### Inviting someone

1. An admin enters one or more email addresses. The people don't need an account yet.
2. Each address gets an email with a personal link that is valid for 7 days. People who are already members are skipped.
3. The person opens the link and sees which workspace it is for, even before logging in.
4. They log in or register with the invited email address and accept. They join as an ordinary member.

An invitation works once and only for the address it was sent to. Inviting the same address again replaces the earlier link.

### Leaving and removing

A person who leaves, or is removed by an admin, also leaves every team and project of that workspace. They are unassigned from its tasks and stop watching them. Their current allocations end, their future ones are removed, and their calendar links to its projects stop working. Their other workspaces are not affected.

### Archiving and deleting

```mermaid
stateDiagram-v2
  [*] --> Active: create
  Active --> Archived: archive
  Archived --> Active: restore
  Archived --> [*]: delete permanently
```

An archived workspace is read-only: members can still open everything, but nothing can be changed. It can be restored at any time. Deleting removes the workspace with all its teams, projects and tasks, and can't be undone.

## Rules and limits

- A workspace always has at least one admin. The last admin can't leave, be removed or become an ordinary member.
- Someone who is the only Project Manager of a project can't leave the workspace or be removed until that project has another one.
- Only an archived workspace can be deleted.
- A name has at most 100 characters. Names don't have to be unique.
- Each workspace gets a short name for links (a slug), such as `acme-engineering`. It is made from the first name and never changes, even after a rename.
- One request can invite up to 50 addresses. If one email can't be sent, none of the invitations in that request count, and the admin can simply try again.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/workspaces` | List my workspaces, archived ones included |
| `POST /api/v1/workspaces` | Create a workspace |
| `GET /api/v1/workspaces/{workspaceId}/members` | List or search the members |
| `POST /api/v1/workspaces/{workspaceId}/invitations` | Invite people by email |
| `POST /api/v1/invitations/lookup` | Show what an invitation is for (no login needed) |
| `POST /api/v1/invitations/accept` | Accept an invitation |
| `PATCH /api/v1/workspaces/{workspaceId}/members/{userId}` | Change a member's workspace role |
| `DELETE /api/v1/workspaces/{workspaceId}/members/{userId}` | Remove a member, or leave |
| `POST /api/v1/workspaces/{workspaceId}/archive` | Archive the workspace |

Example: invite two people.

```http
POST /api/v1/workspaces/3/invitations
Content-Type: application/json

{
  "emails": ["grace@example.com", "linus@example.com"]
}
```

The answer lists who was invited and who was already a member.

All workspace endpoints and fields are in the [workspaces reference](reference/api/workspaces.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid, for example a wrong email address. |
| 403 | `ACCESS_DENIED` | The action needs the admin role, or the invitation was sent to a different email address. |
| 404 | `RESOURCE_NOT_FOUND` | The workspace does not exist or the person is not a member, or the invitation is unknown, used or expired. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. Restore it to make changes. |
| 409 | `WORKSPACE_NOT_ARCHIVED` | Archive the workspace before deleting it. |
| 409 | `LAST_WORKSPACE_ADMIN` | The workspace would be left without an admin. |
| 409 | `LAST_PROJECT_MANAGER` | The person is the only Project Manager of the projects named in the message. |
| 503 | `SERVICE_UNAVAILABLE` | An invitation email could not be sent. Try the whole request again. |

## For developers

- **Where the rules are:** [WorkspaceService](../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java) and [InvitationService](../src/main/java/team/sprintory_backend/workspace/services/InvitationService.java).
- **Access checks:** always use [WorkspaceAccess](../src/main/java/team/sprintory_backend/workspace/services/WorkspaceAccess.java). `requireMember` and `requireAdmin` are for reads and for archive, restore and delete. `requireActiveMember` and `requireActiveAdmin` are for every other change and also refuse an archived workspace.
- **Locking:** role changes and removals lock the workspace row first, so two admins can't demote each other at the same moment.
- **Removing a person** is not a database cascade. `removeMember` cleans up teams, projects, assignees, watchers, allocations and calendar feeds itself. A new table that belongs to a person in a workspace needs the same step.
- **Deleting a workspace** relies on `ON DELETE CASCADE`, so every table under a workspace must declare it.
- **Invitation tokens** are random, and only their hash is stored. Never log a token or put it in the audit log.
- **Fields:** see the [workspace DTOs](reference/dto/workspace.md).

**Related guides:** [Roles and permissions](roles-docs.md) · [Teams](teams-docs.md) · [Projects](projects-docs.md) · [Authentication](auth-endpoints.md) · [Audit log](audit-log-docs.md)
