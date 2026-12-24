# Audit log

## Overview

The audit log records important actions in a workspace: who did what, and when. It helps workspace admins to understand how something changed, for example who removed a member or who archived a project.

Entries are written automatically when an action succeeds. Nobody can add, change or delete them, not even an admin.

The audit log is about the workspace and its projects. The changes to a single task are in its [task history](task-history-docs.md).

## Who can do what

| Action | Who |
| --- | --- |
| Read and filter the audit log | Workspace admins |

Other workspace members get `403`. The project role does not matter: a Project Manager who is not a workspace admin cannot read the log. The log of an archived workspace stays readable.

## How it works

### What an entry contains

| Part | Meaning |
| --- | --- |
| `occurredAt` | The time, in UTC |
| `action` and `area` | What happened, and the group it belongs to |
| `actor` | Who did it. Empty for repeated failed sign-ins, where nobody was signed in |
| `target` | What it was done to, for example a person, a team or a task |
| `project` | The project, if there is one |
| `changes` | Old and new values. An empty old value means "added", an empty new value means "removed" |
| `source` | `ASSISTANT` when the person applied a proposal of the [assistant](ai-docs.md) |

Names are stored as they were at that moment. An old entry therefore still makes sense after a person has left or a project has been renamed.

### What is recorded

**Workspace** (`WORKSPACE`)

| Action | Recorded when |
| --- | --- |
| `WORKSPACE_RENAMED` | The workspace gets a new name |
| `WORKSPACE_ARCHIVED`, `WORKSPACE_RESTORED` | The workspace is archived or restored |
| `MEMBER_INVITED`, `MEMBER_JOINED` | Someone is invited, or accepts an invitation |
| `MEMBER_REMOVED`, `MEMBER_LEFT` | A member is removed, or leaves |
| `WORKSPACE_ROLE_CHANGED` | A member becomes an admin, or stops being one |
| `AI_SETTINGS_UPDATED` | The settings of the assistant change |

**Teams** (`TEAM`)

| Action | Recorded when |
| --- | --- |
| `TEAM_CREATED`, `TEAM_RENAMED`, `TEAM_DELETED` | A team is created, renamed or deleted |
| `TEAM_MEMBER_ADDED`, `TEAM_MEMBER_REMOVED` | Someone is added to a team or removed from it |

**Projects** (`PROJECT`)

| Action | Recorded when |
| --- | --- |
| `PROJECT_CREATED`, `PROJECT_SETTINGS_CHANGED` | A project is created, or its name or description changes |
| `PROJECT_LIFECYCLE_CHANGED` | A project is completed, reopened, archived or restored |
| `PROJECT_MEMBER_ADDED`, `PROJECT_MEMBER_REMOVED` | Someone is added to a project or removed from it |
| `PROJECT_ROLES_CHANGED` | A member's project roles change |
| `BOARD_COLUMN_DELETED` | A board column is deleted, with the place its tasks moved to |
| `SPRINT_STARTED`, `SPRINT_COMPLETED`, `SPRINT_CANCELLED`, `SPRINT_DELETED` | A sprint is started, closed, cancelled or deleted |
| `RETRO_CLOSED` | A retrospective is closed |
| `MILESTONE_CREATED`, `MILESTONE_UPDATED`, `MILESTONE_DELETED`, `MILESTONE_RESTORED` | A milestone changes |
| `ALLOCATION_CREATED`, `ALLOCATION_UPDATED`, `ALLOCATION_DELETED` | A person's allocation changes |
| `PROJECT_FILE_DELETED` | A project file is deleted |
| `REPORT_EXPORTED` | A report is downloaded |
| `JIRA_IMPORTED` | A Jira import created something, with the numbers |
| `GITHUB_REPOSITORY_CONNECTED`, `GITHUB_REPOSITORY_DISCONNECTED` | A GitHub repository is connected or disconnected |
| `GITHUB_AUTO_MOVE_CHANGED`, `GITHUB_BRANCH_COMMITS_CHANGED` | A GitHub setting changes |
| `SLACK_CHANNEL_CONNECTED`, `SLACK_CHANNEL_DISCONNECTED`, `SLACK_SWITCHES_CHANGED` | A Slack connection changes |

**Tasks** (`TASK`)

| Action | Recorded when |
| --- | --- |
| `TASK_DELETED`, `TASK_RESTORED` | A task or subtask is deleted or restored |

**Security** (`SECURITY`)

| Action | Recorded when |
| --- | --- |
| `PASSWORD_RESET` | A person sets a new password with a reset link |
| `LOGIN_FAILED_REPEATED` | 5 wrong passwords for one account within 15 minutes |

Security entries belong to a person, not to one workspace. They appear in the log of every workspace the person is a member of at that moment.

### What is not recorded

- Actions that were refused or changed nothing, such as saving the same name again
- Reading data, except for downloading a report
- Normal sign-ins, sign-outs and registrations
- Consequences of a recorded action: removing a member from the workspace also removes them from its projects, but creates only one entry
- The creation of a workspace. Permanently deleting a workspace also deletes its log

Passwords, tokens and secret links are never recorded.

## Rules and limits

- The newest entries come first, and this order cannot be changed.
- A page has 20 entries by default and at most 100.
- All filters are combined. Several actions or areas can be given, separated by commas; an entry then has to match one of them.
- `from` is included and `to` is not. Both are UTC times.
- The list of people for the filter also contains those who have left the workspace.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/workspaces/{workspaceId}/audit-log` | Read the log; filter with `from`, `to`, `actorId`, `projectId`, `actions` and `areas` |
| `GET /api/v1/workspaces/{workspaceId}/audit-log/actors` | List the people who appear in the log |

Example: changes to project roles in January.

```http
GET /api/v1/workspaces/4/audit-log?actions=PROJECT_ROLES_CHANGED&from=2027-01-01T00:00:00Z&to=2027-02-01T00:00:00Z
```

```json
{
  "content": [
    {
      "id": 412,
      "occurredAt": "2027-01-14T14:05:31Z",
      "action": "PROJECT_ROLES_CHANGED",
      "area": "PROJECT",
      "actor": { "id": 17, "name": "Ada Lovelace", "email": "ada@example.com" },
      "target": { "type": "USER", "id": 23, "name": "Linus Torvalds" },
      "project": { "id": 15, "name": "Mobile App" },
      "changes": [
        { "field": "roles", "oldValue": "MEMBER", "newValue": "PROJECT_MANAGER, MEMBER" }
      ],
      "source": null
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

The endpoints and fields are in the [audit log reference](reference/api/audit-log.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | A filter is invalid, for example an unknown action or a wrong time |
| 403 | `ACCESS_DENIED` | You are not a workspace admin |
| 404 | `RESOURCE_NOT_FOUND` | The workspace does not exist, or you are not a member of it |

## For developers

- **Writing an entry:** call `record` of [AuditLogService](../src/main/java/team/sprintory_backend/audit/services/AuditLogService.java) after the change succeeded, inside the same transaction. If the action is rolled back, the entry disappears too.
- **Real changes only:** return before `record` when nothing changed. Take names before you delete or rename something.
- **A new action** needs a value in [AuditAction](../src/main/java/team/sprintory_backend/audit/models/AuditAction.java) and a migration for the check constraint.
- **Changes by the assistant** are marked through [ChangeSource](../src/main/java/team/sprintory_backend/audit/ChangeSource.java), which is set only while a proposal is applied.
- **No foreign keys** to people and projects, so entries outlive them. Only the workspace is connected.
- **Failed sign-ins** are counted in memory, so a restart sets the count back to zero.
- **Fields:** see the [audit DTOs](reference/dto/audit.md).

**Related guides:** [Task history](task-history-docs.md) · [Workspaces](workspaces-docs.md) · [Roles and permissions](roles-docs.md) · [Assistant](ai-docs.md)
