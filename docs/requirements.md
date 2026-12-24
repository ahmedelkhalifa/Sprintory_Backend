# Requirements

Sprintory was designed from 41 requirements, numbered R01 to R41. This page lists them and shows which guide describes each one.

These are the requirements of the **whole product**. Some of them belong partly or completely to the frontend, which is a separate application. Where that matters, the last section explains what the backend covers.

## 1. Identity and access

| | The system must provide | Guides |
| --- | --- | --- |
| R01 | Registration, login and password reset | [Authentication](auth-endpoints.md) |
| R02 | Workspaces, teams and project membership | [Workspaces](workspaces-docs.md), [Teams](teams-docs.md), [Projects](projects-docs.md) |
| R03 | Roles and permissions | [Roles and access](roles-docs.md) |
| R04 | Access control for workspaces and projects | [Roles and access](roles-docs.md) |
| R05 | An audit log of important actions | [Audit log](audit-log-docs.md) |

## 2. Starting a project

| | The system must provide | Guides |
| --- | --- | --- |
| R06 | Projects with a Scrum or Kanban template | [Projects](projects-docs.md) |
| R07 | Project goals, scope and stakeholders | [Project charter](project-charter-docs.md) |
| R08 | A project charter | [Project charter](project-charter-docs.md) |

## 3. Task management

| | The system must provide | Guides |
| --- | --- | --- |
| R09 | Tasks with type, priority, assignee, status, estimate, labels and description | [Tasks](tasks-docs.md), [Multiple assignees](multiple-assignees-docs.md) |
| R10 | Subtasks, comments and a history for each task | [Tasks](tasks-docs.md), [Comments](comments-docs.md), [Task history](task-history-docs.md) |
| R11 | Dependencies between tasks, without circles | [Dependencies](dependencies-docs.md) |
| R12 | Milestones | [Milestones](milestones-docs.md) |

## 4. Agile tools

| | The system must provide | Guides |
| --- | --- | --- |
| R13 | An ordered product backlog | [Tasks](tasks-docs.md) |
| R14 | Sprint planning with a goal and capacity | [Sprints](sprints-docs.md) |
| R15 | A Scrum board, and starting and closing sprints | [Sprints](sprints-docs.md), [Boards](board-docs.md) |
| R16 | A Kanban board with own columns and WIP limits | [Boards](board-docs.md) |
| R17 | Burndown chart and velocity | [Burndown and velocity](burndown-docs.md) |

## 5. Schedule and time

| | The system must provide | Guides |
| --- | --- | --- |
| R18 | A Gantt chart with dependencies | [Timeline](schedule-docs.md) |
| R19 | Time tracking for each task and person | [Time logging](time-logging-docs.md), [Time reports](time-reporting-docs.md) |

## 6. Resources and reports

| | The system must provide | Guides |
| --- | --- | --- |
| R20 | Planning people's time for projects and tasks | [Allocations](allocations-docs.md) |
| R21 | Workload for each person, with warnings | [Workload](workload-docs.md) |
| R22 | Progress, sprint, time and workload reports | [Reports](reports-docs.md), [Time reports](time-reporting-docs.md) |
| R23 | Report export | [Report exports](report-exports-docs.md) |
| R24 | Dashboards | [Project health](project-health-docs.md), [Reports](reports-docs.md) |

## 7. Collaboration

| | The system must provide | Guides |
| --- | --- | --- |
| R25 | File attachments and sharing | [Task attachments](attachments-docs.md), [Project files](project-files-docs.md), [Avatars and logos](images-docs.md) |
| R26 | Comments, @mentions and project chat | [Comments](comments-docs.md), [Mentions](mentions-docs.md), [Project chat](project-chat-docs.md) |
| R27 | Notifications in the app and by email, with preferences | [Notifications](notifications-docs.md), [Email](email-service.md) |
| R28 | Connections to GitHub, calendars and Slack | [GitHub and calendar](integrations-docs.md), [Slack](slack-docs.md) |

## 8. Delivery and closing

| | The system must provide | Guides |
| --- | --- | --- |
| R29 | Tracking of releases and deliverables | [Milestones](milestones-docs.md) |
| R30 | Completing, archiving and handing over a project | [Project lifecycle](project-lifecycle-docs.md) |
| R31 | Retrospectives for sprints and projects | [Retrospectives](retrospectives-docs.md), [Project lifecycle](project-lifecycle-docs.md) |

## 9. AI assistant

| | The system must provide | Guides |
| --- | --- | --- |
| R32 | Suggested task priorities | [AI assistant](ai-docs.md#suggested-priorities) |
| R33 | Warnings about likely delays | [AI assistant](ai-docs.md#risks-and-bottlenecks) |
| R34 | Detection of workload bottlenecks | [AI assistant](ai-docs.md#risks-and-bottlenecks) |
| R35 | Suggestions for solving these problems | [AI assistant](ai-docs.md#proposals) |
| R36 | Progress summaries in plain language | [AI assistant](ai-docs.md#summaries) |
| R37 | An explanation for every warning and suggestion | [AI assistant](ai-docs.md) |

## 10. Quality

| | The system must provide | Guides |
| --- | --- | --- |
| R38 | Security: roles, separate workspaces and safe files | [Architecture](architecture.md#security), [Roles and access](roles-docs.md) |
| R39 | Good speed with large boards | [Architecture](architecture.md) |
| R40 | A usable interface on every screen size | Frontend |
| R41 | Backups and correct data | [Deployment](deployment.md#backups), [Architecture](architecture.md#keeping-data-correct) |

## What the backend covers

- **R19, timer:** the backend stores finished time entries. A running timer is a frontend feature.
- **R24, dashboards:** the backend delivers the numbers, and the frontend draws the dashboard.
- **R29, releases:** a release or deliverable is tracked as a milestone. There is no separate release object.
- **R31, projects:** a retrospective belongs to a sprint. For a whole project, the lessons learned are recorded when it is completed.
- **R40, interface:** this belongs completely to the frontend.
- **R41, backups:** the backend protects the data with transactions and database rules. Regular backups must be set up on the server.
