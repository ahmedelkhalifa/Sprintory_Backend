# Search

## Overview

The search box finds workspaces, projects, teams and tasks in one place. People can type part of a name or title, or a key such as `MOB-42`.

Each person finds only what they are allowed to see.

## Who can find what

| Result | Who can find it |
| --- | --- |
| Workspace | Its members |
| Project | Its members and the workspace admins |
| Team | Its members and the workspace admins |
| Task or subtask | The members of its project |

A workspace admin who is not a member of a project can find the project, but not its tasks.

## How it works

- The search looks for the text anywhere in the name, title or key. Upper and lower case make no difference.
- Exact matches come first, then names that start with the text, then all others.
- The search can be limited to certain kinds of results, to one workspace or to one project.
- Subtasks are found too, and show the key of their parent task.
- Archived workspaces are included. Deleted tasks are not.

If someone limits the search to a project they can't see, the result is simply empty. The search never reveals that the project exists.

## Rules and limits

- The search text is required and can have up to 255 characters.
- Descriptions, comments, labels and names of people are not searched.
- Results come in pages of 20, or up to 100 with `size`.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/search` | Search everything the person can see |

Example: search for "auth" in the projects and tasks of one workspace.

```http
GET /api/v1/search?q=auth&types=PROJECT,TASK&workspaceId=3
```

One result of the response:

```json
{
  "type": "TASK",
  "id": 61,
  "title": "Write auth tests",
  "subtitle": "MOB · Mobile App",
  "path": "/projects/8/tasks/61",
  "workspaceId": 3,
  "projectId": 8,
  "taskKey": "MOB-57",
  "parentKey": "MOB-42"
}
```

`path` is the path in this API, not a page of the website.

To search within the tasks of one project, with filters such as status or assignee, use the [task list](tasks-docs.md#main-endpoints) instead.

All parameters and fields are in the [search reference](reference/api/search.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | The search text is missing or too long, or a filter is not valid. |
| 401 | `AUTHENTICATION_ERROR` | The person is not logged in. |

## For developers

- **Where the query is:** [UniversalSearchRepository](../src/main/java/team/sprintory_backend/search/repositories/UniversalSearchRepository.java) builds one SQL query with a part for each kind of result. The database does the sorting and paging.
- **Visibility rules are repeated in this query.** If the access rules for projects or teams change, change the query as well.
- **Native SQL:** deleted tasks are not hidden automatically, so the query checks `deleted_at is null` itself. All text from the user is passed as a parameter, never put into the SQL.
- **Speed:** the search has to read every row the person can see. For very large workspaces, a special text index in PostgreSQL would be the next step.
- **Fields:** see the [search DTOs](reference/dto/search.md).

**Related guides:** [Tasks](tasks-docs.md) · [Projects](projects-docs.md) · [Teams](teams-docs.md) · [Workspaces](workspaces-docs.md)
