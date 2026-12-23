# Teams

## Overview

A team is a named group of people inside one [workspace](workspaces-docs.md), such as "Backend" or "Design". Teams save time: a whole team can be added to a project in one step or mentioned in a comment with one `@`.

A team is only a group. Being in a team gives nobody access to a project by itself.

## Who can do what

| Action | Who |
| --- | --- |
| See all teams of the workspace | Workspace admin |
| See a team and its members | Members of that team, and workspace admins |
| Create, rename or delete a team | Workspace admin |
| Add or remove team members | Workspace admin |
| Add a team to a project | Project Manager or workspace admin |

A Project Manager who is not a workspace admin finds only their own teams in the team list.

## How it works

### Adding a team to a project

Everyone who is in the team at that moment becomes a member of the project with the Member role. People who are already in the project keep their roles.

This is a one-time copy, not a link:

- someone who joins the team later is not added to the project
- someone who leaves the team keeps their place in the project
- to bring in new team members, add the team again; only the missing people are added

### Mentioning a team

Writing `@Backend` in a comment notifies the team's members who are also in that project. See [mentions](mentions-docs.md).

### Deleting a team

Deleting a team removes only the group and can't be undone. Its people stay in the workspace and in their projects.

## Rules and limits

- Only workspace members can be in a team. A person can be in several teams.
- A team name is unique within its workspace and has at most 100 characters.
- Up to 100 people can be added in one request. If one of them is not a workspace member, nobody is added.
- Someone who leaves the workspace also leaves its teams.
- In an archived workspace, teams can be viewed but not changed.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/workspaces/{workspaceId}/teams` | List or search the teams the person may see |
| `POST /api/v1/workspaces/{workspaceId}/teams` | Create a team |
| `GET /api/v1/teams/{teamId}/members` | List or search the team's members |
| `POST /api/v1/teams/{teamId}/members` | Add people |
| `DELETE /api/v1/teams/{teamId}/members/{userId}` | Remove a person |
| `POST /api/v1/projects/{projectId}/teams` | Add the team to a project |

Example: add three people to team 4.

```http
POST /api/v1/teams/4/members
Content-Type: application/json

{
  "userIds": [7, 12, 15]
}
```

All team endpoints and fields are in the [teams reference](reference/api/teams.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | Some of the people are not members of this workspace. |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid. |
| 403 | `ACCESS_DENIED` | The person can see the team but is not a workspace admin. |
| 404 | `RESOURCE_NOT_FOUND` | The team does not exist, or the person can't see it. |
| 409 | `CONFLICT` | Another team in the workspace already has this name. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [TeamService](../src/main/java/team/sprintory_backend/team/services/TeamService.java). Adding a team to a project is in [ProjectService](../src/main/java/team/sprintory_backend/project/services/ProjectService.java).
- **Visibility:** a team the person can't see answers 404, the same as a missing one. The refusal for people outside the workspace does not say which ids were wrong, so it reveals nothing about other users.
- **Search** repeats the team visibility rule in its own query. Change both together.
- **Fields:** see the [team DTOs](reference/dto/team.md).

**Related guides:** [Workspaces](workspaces-docs.md) · [Projects](projects-docs.md) · [Mentions](mentions-docs.md) · [Search](search-docs.md)
