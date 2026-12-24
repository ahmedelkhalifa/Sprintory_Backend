# Reference

Look here for exact details: every endpoint, field, error code, setting and database change. To understand how a feature works, start with its [guide](../README.md) instead.

How to read the pages:

- An **endpoint page** lists its operations first. Each operation then shows its parameters and links to the code. Text in square brackets, such as `[VIEW_WORK]`, is the permission it needs.
- A **DTO page** lists the fields of the requests and responses with their Java types. Annotations such as `@NotBlank` are the checks on a field; `—` means there are none.
- With the backend running locally, [Swagger](http://localhost:8080/swagger-ui.html) shows the same endpoints and lets you try them.

## REST groups

| Group | Operations |
| --- | --- |
| [Allocations and workload](api/allocations-and-workload.md) | 8 |
| [Assistant](api/assistant.md) | 20 |
| [Attachments](api/attachments.md) | 5 |
| [Audit log](api/audit-log.md) | 2 |
| [Authentication](api/authentication.md) | 8 |
| [Avatars and logos](api/avatars-and-logos.md) | 9 |
| [Board columns](api/board-columns.md) | 5 |
| [Calendar feeds](api/calendar-feeds.md) | 6 |
| [Chat](api/chat.md) | 11 |
| [Comments](api/comments.md) | 4 |
| [Dependencies](api/dependencies.md) | 3 |
| [GitHub integration](api/github-integration.md) | 7 |
| [Jira import](api/jira-import.md) | 5 |
| [Mentions](api/mentions.md) | 1 |
| [Milestones](api/milestones.md) | 8 |
| [Notifications](api/notifications.md) | 10 |
| [Project charter](api/project-charter.md) | 10 |
| [Project files](api/project-files.md) | 9 |
| [Project health](api/project-health.md) | 2 |
| [Project lifecycle](api/project-lifecycle.md) | 11 |
| [Projects](api/projects.md) | 10 |
| [Reports](api/reports.md) | 5 |
| [Retrospectives](api/retrospectives.md) | 9 |
| [Schedule](api/schedule.md) | 1 |
| [Search](api/search.md) | 1 |
| [Slack integration](api/slack-integration.md) | 7 |
| [Sprints](api/sprints.md) | 19 |
| [Tasks](api/tasks.md) | 12 |
| [Teams](api/teams.md) | 8 |
| [Time logging](api/time-logging.md) | 7 |
| [Workspaces](api/workspaces.md) | 13 |

**Total: 236 operations.** Google sign-in redirects are described in [authentication](../auth-endpoints.md), and the WebSocket messages in [project chat](../project-chat-docs.md) and [live updates](../realtime-work-docs.md).

## DTOs and enums

- [ai](dto/ai.md) — 54 declarations
- [allocation](dto/allocation.md) — 20 declarations
- [attachment](dto/attachment.md) — 12 declarations
- [audit](dto/audit.md) — 11 declarations
- [calendar](dto/calendar.md) — 4 declarations
- [chat](dto/chat.md) — 14 declarations
- [comment](dto/comment.md) — 4 declarations
- [common](dto/common.md) — 2 declarations
- [dependency](dto/dependency.md) — 5 declarations
- [github](dto/github.md) — 12 declarations
- [health](dto/health.md) — 6 declarations
- [jiraimport](dto/jiraimport.md) — 5 declarations
- [mention](dto/mention.md) — 3 declarations
- [milestone](dto/milestone.md) — 9 declarations
- [notification](dto/notification.md) — 18 declarations
- [project](dto/project.md) — 38 declarations
- [report](dto/report.md) — 21 declarations
- [retro](dto/retro.md) — 12 declarations
- [schedule](dto/schedule.md) — 11 declarations
- [search](dto/search.md) — 3 declarations
- [security](dto/security.md) — 8 declarations
- [slack](dto/slack.md) — 8 declarations
- [sprint](dto/sprint.md) — 29 declarations
- [task](dto/task.md) — 14 declarations
- [team](dto/team.md) — 5 declarations
- [timelog](dto/timelog.md) — 9 declarations
- [user](dto/user.md) — 2 declarations
- [workspace](dto/workspace.md) — 9 declarations

## Other references

- [Configuration](configuration.md)
- [Database migrations](database.md)
- [Scheduled jobs and event listeners](runtime.md)
- [Agent tools and proposal handlers](assistant-tools.md)
- [Errors](errors.md)
- [Source and test map](implementation.md)
