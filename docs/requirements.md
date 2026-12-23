# Requirements-to-implementation map

The original requirements, scope and sprint forecasts are preserved in [archive/requirements.md](archive/requirements.md). This index maps their identifiers to current backend documentation. It does not certify every product requirement or frontend/operational acceptance criterion. For example, the backend time entries are not proof of a frontend timer; deliverables map to milestones rather than assuming a standalone release module; responsive UI belongs to the frontend. The current API reference and domain services define actual capabilities.

| Requirement | Original topic | Developer guide(s) |
| --- | --- | --- |
| R01 | Registration, login, and password reset | [auth-endpoints](auth-endpoints.md) |
| R02 | Workspaces, teams, and project membership | [workspaces-docs](workspaces-docs.md), [teams-docs](teams-docs.md), [projects-docs](projects-docs.md) |
| R03 | Roles and permissions (e.g., Admin, Project Manager, Product Owner, Scrum Master, Member, Viewer) | [roles-docs](roles-docs.md) |
| R04 | Access control at workspace and project level | [roles-docs](roles-docs.md), [architecture](architecture.md) |
| R05 | Audit log of key actions | [audit-log-docs](audit-log-docs.md) |
| R06 | Project creation and configuration (Scrum or Kanban template) | [projects-docs](projects-docs.md), [board-docs](board-docs.md) |
| R07 | Project goals, scope, and stakeholders | [project-charter-docs](project-charter-docs.md) |
| R08 | Project charter / brief | [project-charter-docs](project-charter-docs.md) |
| R09 | Tasks/issues with type, priority, assignee, status, estimate, labels, and description | [tasks-docs](tasks-docs.md), [multiple-assignees-docs](multiple-assignees-docs.md) |
| R10 | Subtasks, comments, and per-task activity history | [tasks-docs](tasks-docs.md), [comments-docs](comments-docs.md), [task-history-docs](task-history-docs.md) |
| R11 | Task dependencies (blocks / blocked-by) with cycle prevention | [dependencies-docs](dependencies-docs.md) |
| R12 | Milestones | [milestones-docs](milestones-docs.md) |
| R13 | Product backlog with ordering and prioritization | [board-docs](board-docs.md), [tasks-docs](tasks-docs.md) |
| R14 | Sprint planning (create sprint, set goal, pull items, capacity) | [sprints-docs](sprints-docs.md) |
| R15 | Scrum board with sprint lifecycle (start, close, carry over unfinished work) | [sprints-docs](sprints-docs.md) |
| R16 | Kanban board with configurable columns and optional WIP limits | [board-docs](board-docs.md) |
| R17 | Burndown chart and velocity | [burndown-docs](burndown-docs.md) |
| R18 | Gantt chart (timeline with dependencies) | [schedule-docs](schedule-docs.md) |
| R19 | Time tracking (manual entries, timer, per-task and per-user logs) | [time-logging-docs](time-logging-docs.md), [time-reporting-docs](time-reporting-docs.md) |
| R20 | Resource allocation (people assigned to projects or tasks with a time share) | [allocations-docs](allocations-docs.md) |
| R21 | Workload monitoring (load per person, overallocation flags) | [workload-docs](workload-docs.md) |
| R22 | Reports: progress, sprint, time, and workload | [reports-docs](reports-docs.md), [time-reporting-docs](time-reporting-docs.md) |
| R23 | Report export | [report-exports-docs](report-exports-docs.md) |
| R24 | Dashboards | [project-health-docs](project-health-docs.md) |
| R25 | File attachments and sharing | [attachments-docs](attachments-docs.md), [project-files-docs](project-files-docs.md), [images-docs](images-docs.md) |
| R26 | Communication: comments, @mentions, optional project chat | [comments-docs](comments-docs.md), [mentions-docs](mentions-docs.md), [project-chat-docs](project-chat-docs.md) |
| R27 | Notifications (in-app and email) with user preferences | [notifications-docs](notifications-docs.md), [email-service](email-service.md) |
| R28 | External integrations (GitHub, calendar and Slack) | [integrations-docs](integrations-docs.md), [slack-docs](slack-docs.md) |
| R29 | Releases / deliverables tracking | [milestones-docs](milestones-docs.md) |
| R30 | Project completion, archiving, and handover | [project-lifecycle-docs](project-lifecycle-docs.md) |
| R31 | Sprint and project retrospective | [retrospectives-docs](retrospectives-docs.md) |
| R32 | AI-assisted task prioritization | [ai-docs](ai-docs.md) |
| R33 | Risk prediction: likely delays | [ai-docs](ai-docs.md) |
| R34 | Workload bottleneck detection | [ai-docs](ai-docs.md) |
| R35 | Corrective action suggestions (reassign, reschedule, reduce scope) | [ai-docs](ai-docs.md) |
| R36 | Progress summaries (sprint or project, in natural language) | [ai-docs](ai-docs.md) |
| R37 | Explainability: show why a risk or recommendation was flagged | [ai-docs](ai-docs.md) |
| R38 | Security: role enforcement, data isolation between workspaces, secure file handling | [architecture](architecture.md), [roles-docs](roles-docs.md) |
| R39 | Performance and responsiveness with large boards | [architecture](architecture.md), [integration-tests](integration-tests.md) |
| R40 | Usability and responsive UI | [api-conventions](api-conventions.md) |
| R41 | Reliability: backups and data integrity | [deployment](deployment.md), [reference/database](reference/database.md) |
