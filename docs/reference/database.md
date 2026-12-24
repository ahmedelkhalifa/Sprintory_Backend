# Database migration reference

The backend uses PostgreSQL 16, in production and in the tests. The tables are created and changed by the numbered SQL files below. Flyway runs the missing ones at startup, and then Hibernate checks that the tables match the code.

Never edit a file that has already been merged, because Flyway would then refuse to start. Columns, indexes and rules are in the linked files.

| Version / SQL | Tables created | Tables altered |
| --- | --- | --- |
| [V1__init_schema.sql](../../src/main/resources/db/migration/V1__init_schema.sql) | `users`, `refresh_tokens`, `one_time_tokens` | — |
| [V2__workspaces_teams_projects.sql](../../src/main/resources/db/migration/V2__workspaces_teams_projects.sql) | `workspaces`, `workspace_members`, `workspace_invitations`, `teams`, `team_members`, `projects`, `project_members` | `users` |
| [V3__project_roles.sql](../../src/main/resources/db/migration/V3__project_roles.sql) | `project_member_roles` | `projects` |
| [V4__project_boards.sql](../../src/main/resources/db/migration/V4__project_boards.sql) | `project_boards`, `project_board_columns` | — |
| [V5__project_key_description_board_fixes.sql](../../src/main/resources/db/migration/V5__project_key_description_board_fixes.sql) | — | `project_boards`, `project_board_columns`, `projects` |
| [V6__tasks.sql](../../src/main/resources/db/migration/V6__tasks.sql) | `tasks`, `task_labels` | `projects` |
| [V7__board_configuration_and_status_history.sql](../../src/main/resources/db/migration/V7__board_configuration_and_status_history.sql) | `task_status_history` | `project_board_columns` |
| [V8__audit_log.sql](../../src/main/resources/db/migration/V8__audit_log.sql) | `audit_log_entries`, `audit_log_changes` | — |
| [V9__notifications.sql](../../src/main/resources/db/migration/V9__notifications.sql) | `notifications`, `notification_preferences`, `task_watchers`, `email_outbox` | — |
| [V10__subtasks.sql](../../src/main/resources/db/migration/V10__subtasks.sql) | — | `tasks` |
| [V11__task_history.sql](../../src/main/resources/db/migration/V11__task_history.sql) | `task_history`, `task_comments` | — |
| [V12__project_chat.sql](../../src/main/resources/db/migration/V12__project_chat.sql) | `project_chat_messages` | — |
| [V13__project_charter.sql](../../src/main/resources/db/migration/V13__project_charter.sql) | `project_charters`, `charter_goals`, `charter_stakeholders`, `charter_history` | `projects` |
| [V14__task_attachments.sql](../../src/main/resources/db/migration/V14__task_attachments.sql) | `task_attachments` | `task_history` |
| [V15__sprint_planning.sql](../../src/main/resources/db/migration/V15__sprint_planning.sql) | `sprints`, `sprint_availability`, `sprint_commitments`, `sprint_scope_changes` | `projects`, `tasks`, `task_history` |
| [V16__sprint_close_cancel.sql](../../src/main/resources/db/migration/V16__sprint_close_cancel.sql) | `sprint_outcomes` | `sprints`, `tasks`, `task_history`, `audit_log_entries`, `notifications` |
| [V17__jira_import_provenance.sql](../../src/main/resources/db/migration/V17__jira_import_provenance.sql) | `jira_imported_issues`, `jira_imported_sprints` | — |
| [V18__retrospectives.sql](../../src/main/resources/db/migration/V18__retrospectives.sql) | `retrospectives`, `retro_items`, `retro_votes`, `retro_actions` | `notifications`, `audit_log_entries` |
| [V19__task_dependencies.sql](../../src/main/resources/db/migration/V19__task_dependencies.sql) | `task_dependency` | `tasks`, `task_history`, `notifications` |
| [V20__task_dates.sql](../../src/main/resources/db/migration/V20__task_dates.sql) | — | `tasks`, `task_history` |
| [V21__milestones.sql](../../src/main/resources/db/migration/V21__milestones.sql) | `milestones` | `tasks`, `task_history`, `audit_log_entries` |
| [V22__sprint_daily_snapshots.sql](../../src/main/resources/db/migration/V22__sprint_daily_snapshots.sql) | `sprint_daily_snapshots` | — |
| [V23__time_logging.sql](../../src/main/resources/db/migration/V23__time_logging.sql) | `time_entry` | `task_history` |
| [V24__time_reporting.sql](../../src/main/resources/db/migration/V24__time_reporting.sql) | — | — |
| [V25__allocations.sql](../../src/main/resources/db/migration/V25__allocations.sql) | `allocations` | `audit_log_entries`, `notifications` |
| [V26__project_closed_at.sql](../../src/main/resources/db/migration/V26__project_closed_at.sql) | — | `projects` |
| [V27__report_exports_audit.sql](../../src/main/resources/db/migration/V27__report_exports_audit.sql) | — | `audit_log_entries` |
| [V28__project_lifecycle.sql](../../src/main/resources/db/migration/V28__project_lifecycle.sql) | — | `projects` |
| [V29__project_closure_summaries.sql](../../src/main/resources/db/migration/V29__project_closure_summaries.sql) | `project_closure_summaries` | `tasks`, `audit_log_entries`, `notifications`, `task_history` |
| [V30__project_handover_exports.sql](../../src/main/resources/db/migration/V30__project_handover_exports.sql) | `project_handover_jobs` | `notifications` |
| [V31__integrations.sql](../../src/main/resources/db/migration/V31__integrations.sql) | `github_repository_connections`, `github_links`, `github_webhook_deliveries`, `calendar_feeds` | `projects`, `task_history`, `audit_log_entries` |
| [V32__realtime_work.sql](../../src/main/resources/db/migration/V32__realtime_work.sql) | — | — |
| [V33__multiple_task_assignees.sql](../../src/main/resources/db/migration/V33__multiple_task_assignees.sql) | `task_assignees` | `tasks` |
| [V34__feedback_fixes_and_project_files.sql](../../src/main/resources/db/migration/V34__feedback_fixes_and_project_files.sql) | `project_files`, `task_project_files` | `notifications`, `task_history`, `users`, `projects`, `workspaces`, `audit_log_entries` |
| [V35__slack_integration.sql](../../src/main/resources/db/migration/V35__slack_integration.sql) | `slack_connection`, `slack_oauth_state`, `slack_outbox`, `slack_channel_rate` | `audit_log_entries`, `notifications` |
| [V36__slack_file_credentials.sql](../../src/main/resources/db/migration/V36__slack_file_credentials.sql) | — | `slack_connection` |
| [V37__slack_file_outbox.sql](../../src/main/resources/db/migration/V37__slack_file_outbox.sql) | `slack_file_outbox`, `slack_file_team_rate` | `notifications` |
| [V38__ai_insight_dismissals.sql](../../src/main/resources/db/migration/V38__ai_insight_dismissals.sql) | `ai_insight_dismissals` | — |
| [V39__ai_agent_foundation.sql](../../src/main/resources/db/migration/V39__ai_agent_foundation.sql) | `ai_proposals`, `ai_usage` | `workspaces`, `audit_log_entries` |
| [V40__ai_chat_and_summaries.sql](../../src/main/resources/db/migration/V40__ai_chat_and_summaries.sql) | `ai_conversations`, `ai_messages`, `ai_saved_summaries`, `ai_summary_generation` | — |
| [V41__ai_proposal_apply.sql](../../src/main/resources/db/migration/V41__ai_proposal_apply.sql) | — | `ai_proposals`, `task_history`, `audit_log_entries` |
| [V42__project_chat_channels.sql](../../src/main/resources/db/migration/V42__project_chat_channels.sql) | `project_chat_channels`, `project_chat_read_states` | `project_chat_messages`, `notifications` |
| [V43__ai_priority_orders.sql](../../src/main/resources/db/migration/V43__ai_priority_orders.sql) | `ai_priority_orders` | — |
| [V44__audit_log_gaps.sql](../../src/main/resources/db/migration/V44__audit_log_gaps.sql) | — | `audit_log_entries` |

## Seeing the current schema

The list above is a history, so one table can be changed by several files. To see how a table looks today, start the backend with an empty local database and look at it there.

## Working with the database

- Add a new file for every change, with the next free number. A changed entity without a migration stops the startup.
- A new value of an enum that is stored in the database usually needs a migration too, because the column only accepts known values.
- Handwritten SQL must filter deleted rows itself. The automatic filter works only for normal JPA queries.
