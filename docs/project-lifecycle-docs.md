# Project lifecycle and handover

## Overview

A project doesn't stay open forever. When the work is finished, it can be **completed**. When it is paused or no longer needed, it can be **archived**. In both cases the project becomes read-only, but nothing is lost and it can be opened again.

Completing a project also saves a **closure summary** of what was delivered. A completed project can then be exported as a **handover package**, for example for a client.

## Who can do what

| Action | Who |
| --- | --- |
| Complete, archive, restore or reopen a project | Project Manager or workspace admin |
| Read the closure summary | Every project member |
| Request and download the handover package | Project Manager, or a workspace admin who is in the project |

## How it works

```mermaid
stateDiagram-v2
  [*] --> Active: create
  Active --> Completed: complete
  Completed --> Active: reopen
  Active --> Archived: archive
  Completed --> Archived: archive
  Archived --> Active: restore
  Archived --> Completed: restore
```

Restoring brings an archived project back to the state it had before.

### Completing a project

The manager decides what happens to unfinished tasks and can write down lessons learned:

- **Leave open:** unfinished tasks stay as they are.
- **Close as "Won't do":** unfinished tasks are marked as not going to be done. They stay in their column and don't count as delivered.

The project then becomes read-only and the closure summary is saved. It contains the members, the delivered and unfinished tasks, the sprints and the average velocity.

### Reopening a project

The project can be worked on again, and "Won't do" marks are removed. The old closure summary is kept. Completing the project again adds a new one.

### Archiving a project

Archiving hides the project from the normal project list and from search. A reason can be given. No closure summary is made.

### Handover package

The package is a ZIP file that is prepared in the background. The person who asked for it gets a notification when it is ready, and it can be downloaded for 7 days.

It contains the closure summary, the tasks, comments and task history, and the attached files. The project chat is not included. The package is meant for handing over results, not as a backup.

## Rules and limits

- A Scrum project with an active sprint can't be completed or archived. Close or cancel the sprint first.
- In a completed or archived project, nothing can be changed, including tasks, comments, files and logged time. Reading, reports and downloads still work.
- An archived project keeps its key, so no other project in the workspace can use it.
- Lessons learned have at most 10,000 characters, an archive reason at most 1,000.
- Only a completed project can be handed over, and only one package per project is prepared at a time.
- Reopening the project makes its earlier packages unavailable. Archiving blocks the download until the project is restored.
- A package that would be too large (more than 512 MB of attachments) fails instead of leaving files out.
- The other project members are notified when the project's state changes.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `POST /api/v1/projects/{projectId}/complete` | Complete the project |
| `POST /api/v1/projects/{projectId}/reopen` | Reopen a completed project |
| `POST /api/v1/projects/{projectId}/archive` | Archive the project |
| `POST /api/v1/projects/{projectId}/restore` | Restore an archived project |
| `GET /api/v1/projects/{projectId}/closure-summary` | Get the latest closure summary |
| `POST /api/v1/projects/{projectId}/handover-exports` | Request a handover package |
| `GET /api/v1/projects/{projectId}/handover-exports/{jobId}` | Check whether the package is ready |
| `GET /api/v1/projects/{projectId}/handover-exports/{jobId}/download` | Download the package |

Example: complete a project and close its unfinished tasks.

```http
POST /api/v1/projects/21/complete
Content-Type: application/json

{
  "openTasks": "CLOSE_AS_WONT_DO",
  "lessonsLearned": "Keep the sprint scope realistic."
}
```

Use `"LEAVE_OPEN"` to leave unfinished tasks as they are.

All lifecycle endpoints and fields are in the [project lifecycle reference](reference/api/project-lifecycle.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | The choice for open tasks is missing, or a text is too long. |
| 403 | `ACCESS_DENIED` | The person can see the project, but their role does not allow this action. |
| 404 | `RESOURCE_NOT_FOUND` | The project, summary or package does not exist, has expired, or can't be seen by the person. |
| 409 | `CONFLICT` | The action doesn't fit the project's state, a sprint is still active, or someone else's package is being prepared. The message says which one. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

A change to a completed or archived project also answers 409 `CONFLICT`, with the message "Project is read-only."

## For developers

- **Where the rules are:** [ProjectLifecycleService](../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java) for the states, [HandoverService](../src/main/java/team/sprintory_backend/project/handover/HandoverService.java) for the packages.
- **Locking:** every state change locks the project row. Ordinary changes take the same lock through `ProjectAccess.requireActive`, so nothing can be written while the project is being closed. New code that changes project data must use it too.
- **"Won't do"** is a mark on the task, not a column. Never move such a task to Done, because that would count it as delivered.
- **The closure summary** is saved once and never recalculated, so it can differ from the live [reports](reports-docs.md) after a reopening.
- **Handover jobs** are stored in the database. [HandoverWorker](../src/main/java/team/sprintory_backend/project/handover/HandoverWorker.java) runs them, and [HandoverArchiveBuilder](../src/main/java/team/sprintory_backend/project/handover/HandoverArchiveBuilder.java) writes the ZIP to the same storage as attachments. The person's rights are checked again before the package is released and on every download.
- **Fields:** see the [project DTOs](reference/dto/project.md).

**Related guides:** [Projects](projects-docs.md) · [Sprints](sprints-docs.md) · [Reports](reports-docs.md) · [Attachments](attachments-docs.md) · [Notifications](notifications-docs.md)
