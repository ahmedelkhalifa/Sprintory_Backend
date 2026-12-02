# SPR-150 — legacy Jira formatting repair

## Scope and compatibility

New imports convert supported Jira CSV wiki markup into the shared, validated TipTap JSON for task/subtask descriptions and comments. The old importer stored the literal markup as one paragraph per source line. Conversion is not a general Jira renderer: headings 4–6, complex macros/panels/colors, Jira mention/attachment references, unsupported link schemes, ADF/HTML, malformed/deep lists and malformed tables are not rendered as native equivalents. Unsupported syntax remains text where not interpreted by supported inline syntax. Existing rectangular tables can be edited in the shared editor; merged cells and resizing are not supported. No schema migration is necessary.

## Explicit repair operation

**Do not run the one-time importer again against the production project.** The new importer only affects new imports; the repair is independent, disabled by default, project-scoped, and never runs on startup.

Prerequisites:

1. Run the tests on disposable Testcontainers PostgreSQL and on a local copy of the exact production migration files. Verify frontend table open/edit/save and display. Deploy compatible backend and frontend together (or frontend first).
2. Obtain the actual CSV used for the production migration from Ahmed. The earlier rehearsal CSV may not be identical. No sprint metadata is needed for repair. Take a verified database backup and agree on a rollback plan. Do not repair while users are making changes; use an approved maintenance window that excludes concurrent writes.
3. Temporarily set `SPRINTORY_JIRA_FORMAT_REPAIR_ENABLED=true` **on the backend process/container** and restart through the approved deployment process. Normal `SPRINTORY_JIRA_IMPORT_ENABLED` can remain false. Use an authenticated project manager of the actual active Scrum project. Neither endpoint can operate on another project without its own permissions.
4. In an authenticated API client send multipart `csv` (original file, max 10 MB) to `POST /api/v1/projects/{projectId}/jira-format-repair/preview`. Save the JSON report and review its `findings`, `eligible`, and `planToken`. The preview performs no writes. Inspect source mismatches, missing links, ambiguous comments and any changed descriptions before proceeding.
5. Only after explicit review, send the same CSV to `POST /api/v1/projects/{projectId}/jira-format-repair` with multipart parts `planToken` (exact token from preview) and `confirmation=REPAIR`. A changed plan aborts; every eligible update uses a compare-and-set predicate and the complete operation is one transaction. Save the response as the maintenance record; `updated` is the number of changed text fields, not the number of tasks. Do not blindly retry errors.
6. Preview the same CSV again. Expect zero eligible records for the repaired targets. Verify representative tables, numbered lists, nested lists and comments in the UI. Switch the repair flag back to false and restart. Keep backup and before/after reports according to the team's operational policy. Rollback must restore the affected text fields from the pre-repair backup without overwriting unrelated later data; plan and rehearse it before production.

## Eligibility and safeguards

- A task must have matching immutable `jira_imported_issues` provenance (both source ID and key), belong to the requested project and not be deleted.
- A description is eligible only if it matches the **exact** old importer serialization, conversion would change it, and there is no recorded DESCRIPTION edit in task history. Newer or changed source files can produce skips, not updates to Sprintory content. Previously formatted content is a no-op.
- Legacy comments lack a stored Jira comment ID. Match exact legacy body including the original date/account prefix on the linked task, require exactly one source-to-stored match, and skip edited, deleted or ambiguous comments. This is conservative but cannot establish definitive comment provenance; review candidates with Ahmed. No new comments are created.
- The plan token hashes the project ID, exact CSV bytes, findings and old/new candidate hashes. The apply endpoint recomputes the plan under the project row lock. SQL updates recheck the original value and edit/deletion conditions. This is not a substitute for excluding concurrent application writes during maintenance (the old application does not universally acquire that lock).
- Only `tasks.description` and `task_comments.body` change. No task numbering, status, sprint, assignee, author, timestamps, mentions, history events or notifications are fabricated. No schema migration, synchronization, external Jira calls or production startup hooks are added.
- Report statuses include `ELIGIBLE`, `ALREADY_FORMATTED`, `NO_FORMAT_CHANGE`, `EDITED_OR_SOURCE_DIFFERS`, `EDITED_OR_DELETED_COMMENT`, `AMBIGUOUS_COMMENT`, `COMMENT_NOT_FOUND_OR_EDITED`, `SOURCE_MISSING_OR_KEY_MISMATCH`, `NO_MATCHING_IMPORT_PROVENANCE`, and `DELETED_TASK`. IDs are Sprintory IDs, keys are original Jira keys.

## Local test

`JiraImportIntegrationTest` uses disposable PostgreSQL via `@ServiceConnection`. Set `SPRINTORY_JIRA_REGRESSION_CSV` to an absolute path of the supplied 159-issue rehearsal CSV. The test intentionally passes no sprint JSON (the supplied sprint file is not from the same snapshot). It verifies 149 imported tasks/subtasks, 60 descriptions, 8 table-bearing descriptions, comments, repeat import, and a legacy serialization → dry-run → repair → no-op replay for the real data. Synthetic tests cover edited/ambiguous content and stale tokens. Do not commit the real CSV into Git.
