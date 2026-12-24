# Jira import

## Overview

The Jira import moves a project from Jira Cloud to Sprintory. It reads files exported from Jira and creates the tasks, subtasks, sprints and comments in an empty Scrum project.

It is meant to be used once for each project, when a team changes from Jira to Sprintory. It does not keep the two tools in sync, and it does not connect to Jira itself.

The import is turned off by default. A server administrator turns it on for the time of the move.

## Who can do what

| Action | Who |
| --- | --- |
| Preview an import, run it, list the results | Project Manager |

## How it works

### Importing a project

1. Create a new, empty Scrum project and add the team as members.
2. Export the issues from Jira as **CSV (all fields)**.
3. To keep the sprints, also save the sprint list of the board as JSON. Jira provides it at `/rest/agile/1.0/board/{boardId}/sprint?maxResults=50`.
4. Upload the files for a preview. It changes nothing and shows what would be created, warnings, and problems that prevent the import.
5. Choose which project member each Jira assignee is.
6. Start the import and confirm it with the word `IMPORT`.

Either everything is imported or nothing is.

### What is imported

| Jira | Sprintory |
| --- | --- |
| Story, task, bug | Task of the same type |
| Subtask | Subtask of its task |
| Status | Column "To Do", "In Progress", "In Review" or "Done". "In Review" is added if it is missing |
| Priority, estimate, labels, order | The same |
| Description and comments | Formatted text, as far as the [text format](mentions-docs.md) allows |
| Assignee | The chosen project member, otherwise unassigned |
| Sprint | Sprint with its name, goal, dates and state. Without the sprint file, all tasks go to the backlog |

Tasks get new Sprintory keys. A list shows which Jira issue became which task.

### What is not imported

- Epics, and subtasks whose parent is missing. The preview counts them.
- Files, work logs, watchers, reporters and the history of changes. The original author and date of a comment are added to its text.
- Past sprint results. Imported sprints have no committed or completed points, so the reports show them as unknown and they don't count towards velocity.

## Rules and limits

- The project must be active, use Scrum and contain no tasks or sprints.
- The CSV file can be at most 10 MB and contain 10,000 issues. The sprint file can be at most 1 MB.
- Only the four statuses listed above are accepted.
- Importing the same file again creates nothing new. A newer file is refused, so existing tasks are never changed.
- Assignees must be members of the project before the import. No accounts are created.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `POST /api/v1/projects/{projectId}/jira-import/preview` | Check the files without saving anything |
| `POST /api/v1/projects/{projectId}/jira-import` | Run the import |
| `GET /api/v1/projects/{projectId}/jira-import/mappings` | List which Jira issue became which task |

The files are sent as a form:

| Part | Used for | Required |
| --- | --- | --- |
| `csv` | The exported issues | Yes |
| `sprints` | The sprint list | No |
| `confirmation` | The word `IMPORT` (only when running the import) | Yes |
| `userMappings` | Jira account ids and Sprintory user ids, for example `{"jira-account-id": 17}` | No |

Example: a preview with `curl`. The file `cookies.txt` contains your sign-in.

```bash
curl -b cookies.txt \
  -F "csv=@issues.csv" \
  -F "sprints=@sprints.json" \
  http://localhost:8080/api/v1/projects/12/jira-import/preview
```

All endpoints and fields are in the [Jira import reference](reference/api/jira-import.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | A file is invalid, the project is not suitable, or the confirmation is missing. The message says which |
| 403 | `ACCESS_DENIED` | You are not a Project Manager, or the import is turned off on this server |
| 404 | `RESOURCE_NOT_FOUND` | The project does not exist, or you cannot see it |

## Before a real import

1. Make a backup of the database.
2. Try the import with the same files on a separate test installation, and check the numbers.
3. Export the files again just before the real import, so nothing is missing.
4. Set `SPRINTORY_JIRA_IMPORT_ENABLED=true` and restart the backend.
5. Run the import, then check tasks, subtasks, assignees and sprints.
6. Set the variable back to `false` and restart.

## For developers

- **Where the rules are:** [JiraImportService](../src/main/java/team/sprintory_backend/jiraimport/services/JiraImportService.java). [JiraCsvReader](../src/main/java/team/sprintory_backend/jiraimport/services/JiraCsvReader.java) reads the file, and [JiraDescriptionConverter](../src/main/java/team/sprintory_backend/jiraimport/services/JiraDescriptionConverter.java) converts the text.
- **Safety:** the import runs in one transaction under the project lock and checks everything again, even after a successful preview.
- **Origin:** the original issue id and key are stored for each imported task. They prevent double imports, and the [format repair](jira-format-repair-docs.md) uses them too.
- **Fields:** see the [Jira import DTOs](reference/dto/jiraimport.md).

**Related guides:** [Jira format repair](jira-format-repair-docs.md) · [Tasks](tasks-docs.md) · [Sprints](sprints-docs.md) · [Deployment](deployment.md)
