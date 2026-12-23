# Sprintory backend developer documentation

**Source baseline:** main commit 14e14822c67fe06fd5b8be4847a615ff77b76944, migrations V1–V42. These guides describe backend behavior at that snapshot. The frontend is a separate repository. Historical planning docs are in [archive/](archive/README.md); keep them for context, not as the live API contract. When source changes, update the matching guide and reference. Source and local Swagger are definitive for implementation details.

## Start here
| Guide | What it covers |
| --- | --- |
| [Local development](development.md) | Environment, startup, debugging and commands |
| [Architecture](architecture.md) | Packages, data, transaction and event boundaries |
| [API conventions](api-conventions.md) | REST/JSON/errors, paging, confirmations and PR practice |
| [Roles and access](roles-docs.md) | Exact permission matrix and membership boundaries |
| [Testing](integration-tests.md) | Maven, Testcontainers, focused tests and external smoke tests |
| [Deployment](deployment.md) / [CI/CD](cd-setup.md) | Production configuration, Docker, release and rollback |
| [Requirements map](requirements.md) | Original R01–R41 traceability, not acceptance certification |
| [Source-derived reference](reference/README.md) | 235 REST operations, DTOs, migrations, jobs, configuration, tools and errors |

## Feature guides

| Area | Guides |
| --- | --- |
| Identity and organization | [Authentication](auth-endpoints.md), [Workspaces](workspaces-docs.md), [Teams](teams-docs.md), [Projects](projects-docs.md), [Audit](audit-log-docs.md) |
| Project planning | [Charter](project-charter-docs.md), [Boards](board-docs.md), [Tasks](tasks-docs.md), [Multiple assignees](multiple-assignees-docs.md), [History](task-history-docs.md), [Dependencies](dependencies-docs.md), [Milestones](milestones-docs.md), [Schedule](schedule-docs.md) |
| Scrum | [Sprints](sprints-docs.md), [Burndown and velocity](burndown-docs.md), [Retrospectives](retrospectives-docs.md) |
| Resource management | [Allocations](allocations-docs.md), [Workload](workload-docs.md), [Time logging](time-logging-docs.md), [Time reporting](time-reporting-docs.md) |
| Reporting and delivery | [Reports](reports-docs.md), [Exports](report-exports-docs.md), [Health](project-health-docs.md), [Lifecycle and handover](project-lifecycle-docs.md) |
| Collaboration | [Comments](comments-docs.md), [Mentions/rich text](mentions-docs.md), [Chat channels](project-chat-docs.md), [Board/backlog live stream](realtime-work-docs.md), [Search](search-docs.md), [Notifications](notifications-docs.md), [Email](email-service.md) |
| Files | [Task attachments](attachments-docs.md), [Project files](project-files-docs.md), [Avatars and logos](images-docs.md), [Local/S3 storage](s3-storage-docs.md) |
| Integrations | [GitHub/calendar](integrations-docs.md), [Slack messages/files](slack-docs.md), [Jira import](jira-import-docs.md), [Legacy Jira format repair](jira-format-repair-docs.md) |
| Assistant | [Rules, agent, conversations, summaries, proposals and management actions](ai-docs.md), [Tool/action reference](reference/assistant-tools.md) |

## Maintaining this set
Human-readable guides describe business rules and changes. Reference pages are checked-in source-derived indexes (not dynamic API or generated runtime OpenAPI); they include source links for declarations. Update the affected reference alongside any changed route/DTO/property/migration/tool. Local Swagger reflects live controllers. Historical source comments may refer to old section numbers; those sections remain under archive. No application changes were made to redirect comment references.
