# Documentation index

This page lists every guide. If you are new to Sprintory, start with the [reading paths in the main README](../README.md#how-to-read-the-documentation), which suggest an order.

The guides are listed here in an order that also works for reading from top to bottom: each group builds on the ones before it.

## 1. The basics

| Guide | What you will learn |
| --- | --- |
| [Requirements](requirements.md) | What the system was asked to do, and which guide covers each requirement |
| [Architecture](architecture.md) | How the parts of the backend fit together |
| [Roles and access](roles-docs.md) | Which roles exist and what each one can do |
| [Authentication](auth-endpoints.md) | How people register, log in and stay logged in |

## 2. People and projects

| Guide | What you will learn |
| --- | --- |
| [Workspaces](workspaces-docs.md) | How an organisation gets its own space and invites people |
| [Teams](teams-docs.md) | How people are grouped inside a workspace |
| [Projects](projects-docs.md) | How a project is created, set up and given members |
| [Project charter](project-charter-docs.md) | How goals, scope and stakeholders are recorded |
| [Project lifecycle](project-lifecycle-docs.md) | How a project is completed, archived, reopened and handed over |

## 3. Daily work

| Guide | What you will learn |
| --- | --- |
| [Tasks](tasks-docs.md) | How tasks and subtasks work |
| [Multiple assignees](multiple-assignees-docs.md) | How one task can belong to several people |
| [Boards](board-docs.md) | How columns, moves and WIP limits work |
| [Dependencies](dependencies-docs.md) | How one task can block another |
| [Milestones](milestones-docs.md) | How the project tracks its important dates |
| [Timeline](schedule-docs.md) | How the Gantt chart is built and how date conflicts are found |
| [Task history](task-history-docs.md) | How every change to a task is recorded |
| [Search](search-docs.md) | How to find anything you are allowed to see |

## 4. Scrum

| Guide | What you will learn |
| --- | --- |
| [Sprints](sprints-docs.md) | How a sprint is planned, started, closed and cancelled |
| [Burndown and velocity](burndown-docs.md) | How sprint progress and team speed are measured |
| [Retrospectives](retrospectives-docs.md) | How a team looks back on a sprint and agrees on improvements |

## 5. Time and people

| Guide | What you will learn |
| --- | --- |
| [Allocations](allocations-docs.md) | How people's time is planned across projects and tasks |
| [Workload](workload-docs.md) | How the system shows who has too much to do |
| [Time logging](time-logging-docs.md) | How people record the time they worked |
| [Time reports](time-reporting-docs.md) | How logged time is totalled and filtered |

## 6. Working together

| Guide | What you will learn |
| --- | --- |
| [Comments](comments-docs.md) | How people discuss a task |
| [Mentions and formatted text](mentions-docs.md) | How @mentions and text formatting work |
| [Project chat](project-chat-docs.md) | How chat channels work |
| [Notifications](notifications-docs.md) | Who is told about what, in the app and by email |
| [Email](email-service.md) | How emails are sent and set up |
| [Live board updates](realtime-work-docs.md) | How boards stay up to date without reloading |
| [Task attachments](attachments-docs.md) | How files are added to tasks |
| [Project files](project-files-docs.md) | How one file can be shared across a project |
| [Avatars and logos](images-docs.md) | How profile pictures and logos work |

## 7. Progress and records

| Guide | What you will learn |
| --- | --- |
| [Reports](reports-docs.md) | What the progress, sprint and workload reports show |
| [Report exports](report-exports-docs.md) | How to download a report as PDF or CSV |
| [Project health](project-health-docs.md) | How a project gets its health label |
| [Audit log](audit-log-docs.md) | Which important actions are recorded, and who can see them |

## 8. Connections to other tools

| Guide | What you will learn |
| --- | --- |
| [GitHub and calendar](integrations-docs.md) | How code changes and dates are linked to tasks |
| [Slack](slack-docs.md) | How project news and files reach Slack |
| [Jira import](jira-import-docs.md) | How to bring an existing Jira project into Sprintory |
| [Jira text repair](jira-format-repair-docs.md) | How to fix the formatting of imported texts |

## 9. The assistant

| Guide | What you will learn |
| --- | --- |
| [AI assistant](ai-docs.md) | What the assistant suggests, how it explains itself, and how its proposals are approved |

## 10. Running and changing the backend

| Guide | What you will learn |
| --- | --- |
| [Local development](development.md) | How to run the backend on your computer |
| [API conventions](api-conventions.md) | The rules that every endpoint follows |
| [Tests](integration-tests.md) | How to run and write tests |
| [Deployment](deployment.md) | How to run the backend on a server, back it up and roll it back |
| [CI/CD](cd-setup.md) | How changes are tested and released automatically |
| [File storage and S3](s3-storage-docs.md) | How files are stored, and how to move them to Amazon S3 |

## Reference

The [reference](reference/README.md) has the exact details, taken from the source code:

- [Endpoints](reference/README.md), grouped by feature
- [Error codes](reference/errors.md)
- [Configuration](reference/configuration.md)
- [Database migrations](reference/database.md)
- [Scheduled jobs and events](reference/runtime.md)
- [Assistant tools and actions](reference/assistant-tools.md)
- [Source and test map](reference/implementation.md)
