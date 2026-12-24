# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Sprintory backend — a project management platform (Jira/Asana-like) for SFWE343 Software Analysis and Design, Fall 2026-27. Spring Boot 4.1.1 / Spring Security 7, Java 17, Postgres, Maven.

**The frontend is a separate repository and a separate application.** Never add frontend assets here, and assume the browser talks to this API cross-origin via CORS.

## Where the documentation lives

There are two sets, for two kinds of readers:

- **`docs/archive/` holds the detailed contracts** (every rule, error code, flow and decision). **Wherever this file, a code comment or a test names a contract, such as `docs/tasks-docs.md` or `ai-docs.md §12`, read `docs/archive/<same name>`.** Section numbers (`§`) exist only there. The exceptions are the operational guides, whose current version is in `docs/`: `deployment.md`, `cd-setup.md`, `integration-tests.md`, `s3-storage-docs.md` and `development.md`.
- **`docs/` (without the archive) and `README.md` are the final documentation for people**: short guides, plus `docs/reference/` (endpoints, DTOs, errors, configuration, migrations).

A change in behaviour updates all three in the same PR: the archive contract, the guide in `docs/`, and the matching `docs/reference/` page. Never delete anything in `docs/archive/`.

Rules for the final documentation: plain language, starting with what the feature is; no developer names, dates, ticket or story numbers, progress or decision logs; class names only under "For developers"; no links to `docs/archive/`. Keep the file names and the heading `## 4. Standard error responses` in `api-conventions.md`, because `config/OpenApiConfig` links to them.

`docs/archive/requirements.md` holds all 41 requirements (R01–R41) with their sprint assignments; use those IDs in branches, tickets and PR descriptions. `docs/archive/api-conventions.md` is the team's API and Git contract — read it before adding endpoints.

## Commands

```bash
./mvnw.cmd -B compile                 # compile
./mvnw.cmd -B test                    # run tests
./mvnw.cmd -B -Dtest=SomeTest test         # one test class
./mvnw.cmd -B -Dtest=SomeTest#someMethod test   # one test method
./mvnw.cmd -B clean verify            # what CI runs
./mvnw.cmd spring-boot:run            # run (needs the env vars below)
```

If the wrapper reports `JAVA_HOME is not defined correctly`, it is not inherited from the IDE — set it to a JDK 17 install for the command, e.g. `JAVA_HOME=/c/path/to/jdk-17 ./mvnw.cmd -B compile`.

There is no linter or formatter configured.

## Configuration and environment

`application.properties` resolves everything from environment variables. **`.env` is gitignored and is loaded only by the IntelliJ EnvFile plugin** (wired in `.idea/workspace.xml`, itself gitignored). There is no `spring.config.import`, so Maven runs, plain terminal runs and CI see none of it. `.env.example` lists the key names.

Two traps that cost real time:

- An **empty** variable defeats its default. `COOKIE_SECURE=` makes `${COOKIE_SECURE:false}` resolve to `""`, which then fails to convert to `boolean` at startup. Give every key in `.env` a value.
- `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` have `:dummy` defaults so the context still starts without them. Google sign-in then fails at Google rather than at boot.

Mail defaults point to a local Mailpit (`localhost:1025`, inbox at http://localhost:8025): `docker run -p 1025:1025 -p 8025:8025 axllent/mailpit`. Without it the app still starts, but registration answers 503 because the verification email cannot be sent.

## Full-context integration tests (Testcontainers)

`SprintoryBackendApplicationTests` extends `AbstractIntegrationTest`, which activates the
`test` profile and imports `PostgresTestConfiguration`. The latter declares a PostgreSQL 16
Testcontainers bean with `@ServiceConnection`, managed for the Spring test-context lifetime.
`src/test/resources/application-test.properties` provides a **test-only** HS256 secret, an
unusable dummy JDBC URL as a guard, and Flyway enabled with `ddl-auto=validate`. The `@ServiceConnection`
replaces that dummy URL with the temporary container connection. `DevDataSeeder` is excluded
because it only runs with the `dev` profile. No real DB or auth secrets are needed.

Run `bash ./mvnw -B clean verify` (or `mvnw.cmd -B clean verify` on Windows) with Docker
running. The context test checks both PostgreSQL JDBC connectivity and repository/schema
wiring. Other mocked unit tests do **not** require Docker.

**Before merging to `main`, verify the full build both locally and in CI.** GitHub's hosted
Ubuntu runners provide Docker; Docker must be running locally. See `docs/integration-tests.md`.

## Database migrations (Flyway)

- **Every profile** (dev, prod, the context test) runs Flyway from `src/main/resources/db/migration`
  and then `ddl-auto=validate` (`application.properties`). Dev switched from `ddl-auto=update` on
  10 Dec 2026: a dev database built by Hibernate before that has no Flyway history, so Flyway
  refuses it at startup; drop and recreate it once (`DevDataSeeder` recreates the dev account).
- **Every entity change needs a new `V{n}__description.sql` in the same PR.** Without it the app
  no longer starts locally, and the context test fails in CI.
- Never edit a migration that is merged — Flyway checksums it. Add a new version instead.
- Enum columns have check constraints, so adding an enum value also needs a migration.

## Deployment

**`docs/deployment.md` is the deployment runbook.** Production is one VPS running
`deploy/docker-compose.yml`: Postgres, the backend image pulled from Docker Hub (built from the root
`Dockerfile`, tests skipped because CI runs them), and Nginx Proxy Manager, which is configured in its
web UI — there is no Nginx config in this repo. `.github/workflows/cd.yml` builds, pushes and deploys
the image when it is switched on (`docs/cd-setup.md`).

- Frontend and API must be `app.<domain>` and `api.<domain>` (same site), because the auth cookies
  are `SameSite=Lax`.
- `application-prod.properties` sets `server.forward-headers-strategy=framework` so Spring sees the
  proxy's `https`; the Google `redirect_uri` depends on it.
- Under compose, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and `SPRING_PROFILES_ACTIVE` come from the
  compose file, not from `deploy/.env`.

## R01 status

**`docs/auth-endpoints.md` is the authentication contract**: endpoints, flows, cookies, every error code, configuration, decisions, and an implementation-status table. Change the code and that file in the same PR.

All `AuthService` methods are implemented and unit-tested (`AuthServiceTest`, `OneTimeTokenServiceTest`, `AuthControllerTest`, `AuthRequestValidationTest`). These are mocked tests, so the real queries, Spring wiring and SMTP still need the manual end-to-end run with Mailpit before R01 can be closed. `pom.xml` configures Lombok explicitly as an annotation processor; keep that.

## Authentication architecture

This is the part that needs several files to understand.

**Stateless.** `SessionCreationPolicy.STATELESS`, no server-side session, nothing is persisted between requests except the token rows. "Logging someone in" *is* setting the cookie — there is no `saveContext` call to make.

**Three tokens, two mechanisms:**

| | Access token | Refresh token | Link token (verify email / reset password) |
|---|---|---|---|
| Form | HS256 JWT, `sub` = email | opaque 32 random bytes | opaque 32 random bytes |
| Storage | nowhere | `refresh_tokens` row, SHA-256 hash only | `one_time_tokens` row with a `purpose`, SHA-256 hash only |
| Carried in | `access_token` cookie, path `/` | `refresh_token` cookie, path `/api/v1/auth` | `?token=` of the emailed frontend link |
| Revocable | no, TTL only (15 min) | yes — the row *is* the validity | yes — consumed on use; a new link replaces older ones |

Random generation and hashing live in one place, `OpaqueTokens`, shared by `RefreshTokenService` and `OneTimeTokenService`. Because refresh tokens are not JWTs, they cannot be replayed through `JwtAuthenticationFilter`, which is why no `type` claim is needed. `verifyAndConsume` is single-use and returns the consumed row so `refresh` can carry over its `rememberMe` flag (persistent vs. session cookies, see `AuthCookieFactory`). Logout calls `revokeAllForToken`, which signs the owner out on every device; password reset calls `revokeAll(user)`. Expired rows are deliberately *not* deleted on the failure path (the throw would roll the delete back) — nightly `@Scheduled` jobs clear both tables, which is why the application class carries `@EnableScheduling`.

**Login order matters.** `SecurityConfig.authenticationProvider()` moves the enabled/locked checks to *after* the password check. Spring's default order would answer a wrong password on an unverified account with 403 `ACCOUNT_NOT_ACTIVATED`, revealing that the email is registered.

**Emails in `AuthService`.** `register` sends the verification email as the last step inside its transaction, so a delivery failure rolls the account back (503). `forgotPassword` catches and logs delivery failures on purpose: a 503 only for registered emails would reveal which addresses exist.

**Request path:** `JwtAuthenticationFilter` reads the `access_token` cookie, validates it, loads the user through `AppUserDetailsService`, checks `isEnabled()`, and populates the context. Any failure clears the context silently so `AppAuthenticationEntryPoint` produces the normal 401 JSON instead of a 500. Note that `isEnabled()` is only consulted when the token is presented — disabling a user does not invalidate a token already issued; revoking their refresh tokens bounds it to the access TTL.

**CSRF is disabled on purpose** (decided 21 Oct 2026). Consequence: `SameSite=Lax` on the auth cookies is the only CSRF protection left. **Do not move a cookie to `SameSite=None` without re-enabling CSRF**, and keep state-changing auth endpoints on POST.

**Google sign-in** (`security/oauth2/`):
- `CookieAuthorizationRequestRepository` exists because the only implementation Spring ships is session-backed and this app is stateless. Without it the callback fails with `authorization_request_not_found`. The cookie must be `SameSite=Lax` — `Strict` withholds it on exactly the cross-site navigation back from Google. It is not signed; someone able to set it could pin `state`.
- `AppOidcUserService extends OidcUserService`, **not** `DefaultOAuth2UserService` — the registration requests the `openid` scope, so the OIDC path runs and a plain `userService` would never be called. Wire it with `.oidcUserService(...)`.
- An email already registered with a password gets `USE_PASSWORD_LOGIN`; it never silently links accounts. Both handlers redirect to the separate frontend and never put tokens in the URL.
- Enabling `oauth2Login` also switches on Spring's generated `/login` page. Harmless, suppressible with `.loginPage(...)`.

## Workspaces (R02)

**`docs/workspaces-docs.md` is the workspaces contract** (endpoints, invitation flow, slugs, archive/delete, pagination rules, error codes, status table), **`docs/teams-docs.md` the teams contract** and **`docs/projects-docs.md` the projects contract**. Change the code and the matching file in the same PR.

- **Every access check goes through `workspace/services/WorkspaceAccess`.** `requireMember` / `requireAdmin` for reads and for archive/restore/delete; `requireActiveMember` / `requireActiveAdmin` for anything that changes data — they also refuse an archived workspace with 409 `WORKSPACE_ARCHIVED`. A non-member gets the same 404 as a missing workspace; a member without the role gets 403.
- **Permanent workspace delete relies on the database's `ON DELETE CASCADE`.** Every table that hangs off a workspace (or a user) must put `@OnDelete(action = OnDeleteAction.CASCADE)` on that `@ManyToOne`, or the delete fails on the foreign key.
- Invitations are addressed to an email, not a user, so they have their own table (`WorkspaceInvitation`) instead of `one_time_tokens`, but use the same `OpaqueTokens`. Replacing an invitation uses a bulk `@Modifying` delete on purpose: Hibernate flushes inserts before derived deletes, which would hit the (workspace, email) unique constraint.

## Roles and permissions (R03)

**`docs/roles-docs.md` is the roles contract** (roles, permission matrix, rules, error codes, status). Change the code and that file in the same PR.

- **Every check inside a project goes through `project/services/ProjectAccess`** and asks for a `ProjectPermission`, never a role name: `requireVisible` (404), `require(…, permission)` (403), `requireActive(…, permission)` (also 409 archived). A new feature (tasks, sprints, backlog, settings) adds one such call per action.
- **The matrix lives in `ProjectRole`**: each role lists its permissions, and `permissionsOf` combines a person's roles. Workspace admins get `ProjectPermission.WORKSPACE_ADMIN` in every project, which deliberately excludes `VIEW_WORK`. `ProjectTemplate` decides which roles a project offers.
- "At least one admin / Project Manager" checks run under a row lock (`WorkspaceRepository.lockById`, `ProjectRepository.lockById`). Keep that when adding a path that removes an admin or a Project Manager.
- Leaving a workspace is **not** an `ON DELETE CASCADE`: it deletes only the `workspace_members` row, so `WorkspaceService.removeMember` deletes the person's team and project rows of that workspace explicitly, and unassigns them from its tasks. A new per-workspace membership table needs the same, and every path that takes someone out of a project must call `TaskRepository.unassignInProject` (or `unassignInWorkspace`) and delete their task watchers (see Notifications below).
- A new `ProjectRole` value needs a migration changing `ck_project_member_roles_role`; a new `ProjectPermission` needs only code and the matrix test.
- Story 6's endpoints and DTO fields are built by another developer, against `docs/roles-docs.md` §3.

## Projects and boards (R06)

The contract is `docs/projects-docs.md` (§3.1 create, §3.8 board, §3.9 settings); column configuration and WIP limits (R16, PMP-28) are in `docs/board-docs.md`.

- **The board is created with the project**, in `ProjectService.create`'s transaction, by `ProjectBoardService.initialize` (`Propagation.MANDATORY`). Default columns and the backlog/sprints/WIP flags come from one strategy per template in `project/strategy/`; `ProjectBoardStrategies` fails at startup if a template has no strategy or two. The flags are not stored: the template never changes.
- A new `ProjectTemplate` value needs a strategy class, a migration for `ck_projects_template`, and its roles in `ProjectRole`.
- **The project key never changes** (`updatable = false`): task keys are built from it. It is stored upper-case (`Locale.ROOT`) and unique per workspace (`uk_projects_workspace_key`); the service checks first for a clean 409 `PROJECT_KEY_TAKEN`, the constraint catches races. The column is `project_key` because `key` is an SQL keyword.
- `GET /board` needs `VIEW_WORK` **or** `CONFIGURE_BOARD`. A workspace admin who is not in the project (they hold `CONFIGURE_BOARD` through `ProjectPermission.WORKSPACE_ADMIN`) therefore sees the columns and their task counts, but every task endpoint still answers them 403. Adding, renaming, reordering, recategorizing and deleting columns need `CONFIGURE_BOARD` (Project Managers and workspace admins). Settings need `EDIT_SETTINGS`.
- **Columns have a category** (`TODO` / `IN_PROGRESS` / `DONE`), independent of the name. "Done" means a `DONE`-category column, never a name or the rightmost position. A board always keeps at least one `TODO` and one `DONE` column, and 2–10 columns in total. Kanban's Backlog is fixed at position 0 and stays `TODO`.
- **Columns are soft-deleted** (`deleted_at`, `@SQLRestriction`). Names and positions are unique only among live columns (partial unique indexes in V7). Deleting a column that holds tasks needs a target column; the tasks move there and each move gets a STATUS entry in `task_history`.
- **WIP limits are soft**, Kanban only, never on Backlog or `DONE` columns: a move past the limit succeeds and returns a warning. Counts are top-level tasks only (`TaskRepository.countByProjectIdAndStatusIdAndParentIsNull`); subtasks never count.
- Board columns keep their ids. Change default columns of existing boards by renaming rows in a migration, not by deleting and recreating them, once tasks point at columns.
## Tasks (R09) and universal search

Contracts: `docs/tasks-docs.md` and `docs/search-docs.md`. Damir built the controllers, DTOs and filters; the rules live in `task/services/TaskApiService`.

- **Soft delete.** `Task` carries `@SQLRestriction("deleted_at is null")`, so no JPA query returns a deleted task. **Native SQL does not get that filter**: write `deleted_at is null` yourself (as `UniversalSearchRepository` does).
- **Keys** (`MOB-42`): `ProjectRepository.incrementTaskNumber` (an UPDATE, which also takes the project row lock) then `findLastTaskNumber`. `Project.lastTaskNumber` is `updatable = false` so a project save never writes back a stale value. The counter never decreases: keys are never reused.
- **Status is a board column** (`status_column_id`), with **no cascade** on purpose. Scrum's "backlog" means "in no sprint"; Kanban's backlog is its first column.
- **Order:** `board_position` and `backlog_rank` are sparse (`TaskRanks.GAP`, 1,000,000 apart); a move takes the midpoint and renumbers the list only when there is no room. Every create and move runs under the project row lock (`incrementTaskNumber` or `ProjectRepository.lockById`). Read a column's max **before** the moving task joins it, or the auto-flush counts the task itself.
- **Universal search** is one native `UNION ALL` in `search/repositories/UniversalSearchRepository`. Every part must alias all its columns (a UNION takes its names from whichever part comes first). Its visibility rules duplicate `ProjectAccess` and the team rules: change both together.
- `JpaSpecificationExecutor` adds `delete(Specification)`, so Mockito's `delete(any())` on `TaskRepository` is ambiguous; use `any(Task.class)`.
- **New dates on the task PATCH that create a schedule conflict need `confirmScheduleConflict`** (409 `SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED`, `docs/schedule-docs.md` §5). `ScheduleService.newConflicts` compares the Timeline's own `ScheduleConflicts.find` before and after; it runs before the task changes, so the auto-flush never writes a half-edited task. Keep the conflict rules in `ScheduleConflicts` only.
- `TaskApiService` publishes `TaskCreated` and `TaskAssigned` (R27); keep publishing `TaskAssigned` only when the assignee changes to another person.
- **Subtasks (PMP-132) are `Task` rows with a `parent`**, one level only, and they share the project's key sequence. Their estimate is `estimateMinutes`, never story points. They are created, listed and edited through `SubtaskService` (the task PATCH refuses them), but delete and restore go through `TaskApiService`. The task list, board cards and WIP counts show top-level tasks only (`parent is null`). Moving a parent into a `DONE` column while subtasks are open needs `confirmOpenSubtasks` (409 `OPEN_SUBTASKS_CONFIRMATION_REQUIRED`), whether by a task move or by deleting a column into a `DONE` column (`ProjectBoardService.delete`). A parent's delete cascades to the children that were live (`deleted_with_parent_id`), and its restore brings back exactly those. Contract: tasks-docs §11.

## Time logging (R19, PMP-49 / PMP-144)

Contract: `docs/time-logging-docs.md`; module `timelog/`, table `time_entry` (V23). Entries extend `BaseEntity`; author `user_id` is immutable and independent of audit fields. Only the author with `LOG_TIME` can mutate entries; task totals are derived, and non-members (including workspace admins) get 404.

- **Every time-entry write path** (including future Jira worklog imports) must take the project row lock before the transaction-scoped PostgreSQL advisory lock `pg_advisory_xact_lock(hashtextextended(cast(? as text), 0))`, with key `sprintory:time:<workspaceId>:<userId>`. For inserts/updates, validate the 1440-minute daily cap under that lock across all projects in the workspace, excluding the edited entry; deletes take the same lock and only reduce usage. Use READ COMMITTED so the sum sees preceding committed writes after waiting. Do not bypass this with raw SQL imports. Entries on soft-deleted tasks still consume capacity; soft-deleted entries do not.
- Keep lifecycle and permission checks around the project lock; read lifecycle from the database after locking rather than using a cached entity. Read endpoints use a consistent repeatable-read snapshot. Notes are plain text and never copied into public task history.

## Time reporting (R19, PMP-50)

Contract: `docs/time-reporting-docs.md`; `TimeReportService` authorizes the read and resolves the effective user before calling `TimeReportRepository`. `TIME_VIEW_ALL` is granted only to Project Manager, Product Owner and Scrum Master; workspace admin status alone never grants report access. Preserve the original PMP-49 personal-list array (`mine=true`, omitted scope, or `scope=mine`). Explicit `scope=all` returns the paginated task/subtask report.

- The SQL repository uses one project-bound predicate for the page and every aggregate, excluding deleted entries and tasks. Use repeatable read for a consistent authorization, page and totals snapshot. Do not calculate totals from the visible page or fetch entries from another project. The V24 partial project/date index supports range reads.
- Sprint and milestone filters follow the task's current parent association for subtasks; they are not historical worklog snapshots. Former members remain visible by author ID and current user name; deleted accounts have a safe fallback. Reports are read-only and must not bypass the time-entry write rules above. Reuse these filtered reads for PMP-55 rather than introducing a second source of truth.

## Sprints (R14, R15: PMP-119, PMP-40, PMP-41)

**`docs/sprints-docs.md` is the sprints contract** (planning, close preview, close, cancel, carry-over, capacity, Scrum board fields, errors). Change the code and that file in the same PR. Tables are in `V15__sprint_planning.sql` and `V16__sprint_close_cancel.sql`; both are merged or about to be, so a schema change is a new version.

- **All rules live in `sprint/services/SprintService`.** Every write goes through `writable` / `writableSprint(actor, id, permission)`: permission check, then the project row lock, then load the sprint. `MANAGE_SPRINTS` (Scrum Master) for everything except cancel, which needs `CANCEL_SPRINTS` (Product Owner, plus Project Manager as override; never the SM).
- **States** `PLANNED → ACTIVE → COMPLETED | CANCELLED`; at most one ACTIVE per project (partial unique index). `SprintStatus.isEnded()` is the read-only check: use it, never `== COMPLETED`, so cancelled sprints are covered too. Velocity reads COMPLETED only, so cancelled sprints never count.
- **Dates:** `SprintService.occupiedUntil` is the exclusive end of the dates a sprint holds. An ended sprint frees the day it ended, so the next sprint can start that same day.
- **The sprint is stored on the parent task**; subtasks inherit it in responses and move with it. Done means a `DONE`-category column, with no partial credit.
- **Tasks of an ended sprint are read-only** (with their subtasks): every task write path calls `TaskApiService.requireOpenSprint` (409 `CONFLICT`). Comments, attachments and time logging stay allowed. A new path that edits, moves or deletes a task needs the same call.
- **Close and cancel are one transaction each** and share `split` (done vs unfinished), `end` (status, `completedAt`, frozen points) and `carryOver`. Carry-over moves unfinished parents to the top of the backlog (`TaskRanks.above`, read the backlog's first rank **before** they join it) or to the front of a PLANNED sprint. It also bumps `carryOverCount`, writes `CARRIED_OVER` through `TaskStatusHistoryService.recordCarriedOver`, and writes the `sprint_outcomes` rows. Then comes the audit entry (`SPRINT_COMPLETED` / `SPRINT_CANCELLED`, the cancel with its reason), and the event last.
- **Closing before `endDate`** needs `confirmEarlyClose` (409 `EARLY_CLOSE_CONFIRMATION_REQUIRED`); the goal answer is required. Post-start scope moves go through `SprintScopeHistoryWriter` (burndown log plus task history).
- **Scrum board:** `taskCount` / `subtaskCount` on board columns stay project-wide (WIP and the column-delete target rule depend on them). The Scrum board reads `sprintTaskCount` / `sprintSubtaskCount` and `activeSprint` instead.
- `SprintResponse` carries `hasRetro` / `retroId`, looked up only for ended sprints (the history list in one query).

## Sprint retrospectives (R31, PMP-44)

**`docs/retrospectives-docs.md` is the retrospectives contract** (endpoints, bodies, rules, errors, notifications, frontend flows). It was written before the code for the frontend (Mobeen); change the code and that file in the same PR. Tables are in `V18__retrospectives.sql`.

- **All rules live in `retro/services/RetroService`.** Permissions: `VIEW_WORK` to read, `RETRO_CONTRIBUTE` (all but Viewer) for cards and votes, `RETRO_MANAGE` (PM, PO, SM; not workspace admins) to open, create actions, close and delete anyone's card. Writes go through `writable(actor, projectId, permission, notFoundMessage)`: an invisible project gives the resource's own 404 ("Sprint/Retrospective/Card not found."), and a completed or archived project is 409 `CONFLICT`.
- **Locks.** Opening takes the project row lock (idempotent: 201 created / 200 existing; `UNIQUE(sprint_id)` is the backstop). **Every change inside a retro takes the project row lock first** (`writable` → `ProjectAccess.requireActive`, after reading the project id with `findProjectIdById`), **then the retro row lock** (`RetrospectiveRepository.lockById`); edit, delete and votes then read the card's retro id (`findRetroIdById`), lock, and only then load the card, because a card read before the lock would overwrite a concurrent delete (Hibernate writes every column). Order is project → retro, the same as the assistant's apply; the opposite could deadlock.
- **Cards** are rich text like comments (`RichTextParser`, 1,000 characters, `MentionService` before writing, `RetroMentioned` for new mentions). Deleted cards are soft-deleted and never listed; the delete also bulk-deletes their votes. Votes: 1 per card, 3 per retro, checked under the retro lock (409 `ALREADY_VOTED` before `NO_VOTES_LEFT`).
- **Actions are real tasks**, created through `TaskApiService.create` (type `TASK`, label `retro-action`, owner as assignee), so the key, history and `TaskAssigned` are the normal ones; that call also checks `EDIT_TASKS`, which every `RETRO_MANAGE` role must keep. A chosen `PLANNED` sprint is checked **after** the create (it holds the project lock that starting a sprint needs) and the task goes last in it. `RetroAction.taskId` is a plain id, not a `@ManyToOne`, because `Task` has `@SQLRestriction`: a deleted task is shown by its `taskKey` snapshot.
- **Close** writes the audit entry `RETRO_CLOSED` (target: the sprint) and then publishes `RetroClosed`. Opening publishes `RetroOpened` only when it created the retro; `SprintCompleted` / `SprintCancelled` trigger `RETRO_REMINDER` to the other members whose roles have `RETRO_MANAGE` (derived from `ProjectRole`, never role names).
- New 409 codes come from `retro/exceptions/RetroConflictException` (one handler in `ExceptionHandler`).

## Milestones (R12, PMP-46)

**`docs/milestones-docs.md` is the milestones contract** (endpoints, progress and status, errors, frontend flows, decisions). It was written before the code for the frontend (Amir); change the code and that file in the same PR. Table and `tasks.milestone_id` are in `V21__milestones.sql`.

- **All rules live in `milestone/services/MilestoneService`**, including both linking endpoints (`POST /milestones/{id}/tasks`, `PUT /tasks/{id}/milestone`). Permissions: `VIEW_WORK` to read, `MILESTONE_MANAGE` (PM, PO) to create, edit, delete and restore, `MILESTONE_LINK` (all but Viewer) to link. Neither is in `ProjectPermission.WORKSPACE_ADMIN`.
- **Writes go through `writable`**: permission, then a read-only project → 409 `CONFLICT`, then the project row lock. Edit, delete and link read the milestone's (or task's) project id first, lock, and only then load the entity, as retro cards do. The lock serializes the 50 limit, the name check and linking against a delete.
- **Progress and status are never stored.** `TaskRepository.countByMilestone` reads a whole list's progress in one grouped query (live top-level tasks; done = `DONE` category); `MilestoneStatus.of` and `MilestoneProgress.of` are pure. "Today" is the server's date.
- **One milestone per task**, top-level only: `Task.milestone`; a subtask's `TaskResponse.milestone` is its parent's. The task list fetches it in the page query (`@EntityGraph` on `findAll`); keep it there to avoid N+1. The task PATCH never changes it.
- **Delete is soft and unlinks every task**, deleted ones included (native `clearMilestoneIncludingDeleted`), so a restored task never points at a deleted milestone: `Milestone` has `@SQLRestriction`, and a lazy load of a deleted one would fail. Live tasks get a `MILESTONE` history entry. Restore never relinks.
- Every link change goes through the private `link(task, milestone, actor)`, which writes `TaskStatusHistoryService.recordChange(..., MILESTONE, oldName, newName, ...)` only on a real change. Linking writes no audit entry; create, edit, delete and restore do.
- New 409 codes come from `milestone/exceptions/MilestoneConflictException`. The Gantt (`schedule/`, PMP-48, `docs/schedule-docs.md` §4) reads `milestones` and `tasks.milestone_id` through its own projections in `ScheduleRepository`; change them together with the milestone model.

## Burndown and velocity (R17, PMP-42)

**`docs/burndown-docs.md` is the burndown and velocity contract** (endpoints, every response field, calculation rules, snapshots, frontend flows, decisions). It was written before the code for the frontend (Amir, Aliaksandr); change the code and that file in the same PR. Table in `V22__sprint_daily_snapshots.sql`. Everything lives in `sprint/`; both reads are in `SprintService` and need only `VIEW_WORK`.

- **Snapshots** (`sprint_daily_snapshots`, one row per sprint and UTC day) are written only by `SprintSnapshotWriter.record` (`MANDATORY`), through a native upsert, at start, at close/cancel and by `SprintSnapshotJob` (23:55 UTC, one transaction per sprint). **The close/cancel snapshot must run before `carryOver`**, which moves unfinished tasks out of the sprint; keep `recordFinalSnapshot` there. Ended sprints are never written again.
- The totals come from one JPQL aggregate, `TaskRepository.sprintTotals` (live top-level tasks; done = `DONE` category). Today of an active sprint is always computed live, never read from its snapshot.
- **`BurndownCalculator` is pure** (no repositories, today passed in) and builds the whole `BurndownResponse`; test rule changes there. The 10 % status threshold is its one constant. A missing day repeats the previous one; the axis starts at the Start point and runs to the later of `endDate` and the last actual day.
- **Velocity and the capacity suggestion share one query and one average** (`SprintService.lastCompleted` / `averaged`, `AVERAGE_OF = 3`, `SprintCapacityCalculator.average`): COMPLETED sprints with points only, so cancelled and Jira-imported sprints never count. Change them together.

## Allocations (R20, PMP-52)

**`docs/allocations-docs.md` is the allocations contract** (endpoints, load check, warnings, card, errors, frontend flows, decisions). It was written before the code for the frontend (Alex); change the code and that file in the same PR. Table in `V25__allocations.sql`. PMP-53 (workload) builds on the same table and `AllocationLoad`.

- **All rules live in `allocation/services/AllocationService`.** Permissions: `ALLOCATION_MANAGE` (PM and workspace admins) to write and for the load check; `ALLOCATION_VIEW_ALL` or `ALLOCATION_MANAGE` to see everyone; `ALLOCATION_VIEW_OWN` (every role but Viewer) to see one's own. **Only people who hold `ALLOCATION_VIEW_OWN` can be allocated**; check the permission, never the role name.
- **No database constraint prevents overlaps** (decided 4 Dec 2026, no `btree_gist`). Every write takes the project row lock before its overlap check, as milestones do (edit and delete read the project id first, lock, then load). Any new write path (an import, a script) must take the same lock and run the same check.
- **Soft-deleted tasks:** `Allocation` has `@SQLRestriction`, but that does not hide allocations of a deleted task. Every read query adds `AllocationRepository.LIVE_TASK` itself; keep it on new queries.
- **`AllocationLoad` is pure** (sweep line over date spans): the peak for the load check and the card, and the task-share warnings. Totals add project allocations only, in this project and in the workspace's other `ACTIVE` projects; task allocations are part of a project share and never added.
- **Leaving:** every path that takes someone out of a project or workspace, or makes them unable to be allocated, calls `AllocationRepository.endOrDeleteInProject` / `endOrDeleteInWorkspace` next to `unassignIn...` (running allocations end today, future ones are soft-deleted; no audit, no notification).
- Audit `ALLOCATION_CREATED/UPDATED/DELETED` (target: the person) and the `AllocationChanged` event only on real changes.

## Workload (PMP-53)

- Contract: `docs/workload-docs.md`. Read-only on V25, no new migration or permissions. `WorkloadService` uses the existing `AllocationLoad` sweep line and bulk queries. Current non-Viewer members only; the workload API requires project membership, unlike the allocations admin exception. The capacity response's `workloadScope` controls its new fields independently of the original allocation scope.
- The workload query must filter raw `taskId is null`, active projects, live allocations and current memberships, and never expose other project identities. Weekly peaks use the first tied day's split; every tied date is included. Warnings merge consecutive overloaded days. No notifications or writes.

## Reports (R22, PMP-55)

**`docs/reports-docs.md` is the reports contract** (Progress, Sprint and Workload history reports, every field, rules, errors, frontend flows, decisions). Change the code and that file in the same PR. Everything lives in `report/`; PMP-56 exports call the same services and DTOs.

- **Read-only and computed on request**, one `REPEATABLE_READ` transaction per report. Non-members (workspace admins included) get 404. Progress and Sprint need `VIEW_WORK`; Workload history reuses `WorkloadService.scope` (ALL / OWN / 403), never role names.
- **The rules live in pure calculators** (`ProgressReportCalculator`, `SprintReportCalculator`, `WorkloadHistoryCalculator`): no repositories, today passed in. Test rule changes there. `ProgressReportCalculator.percent` (half up, 20/26 = 77) is shared.
- **Progress:** top-level live tasks, done = `DONE` category, unestimated = 0 points; percent by points when any task has points, else by count. The milestones section is `MilestoneService.list` itself, and the conflict count is `ScheduleService.conflicts` (found project-wide, kept when they touch a filtered task), so both match their pages; PMP-57 reuses the latter. The trend's completion day is the last `STATUS` history entry of a task now done, else its `created_at` (native query, writes `deleted_at is null` itself).
- **Sprint report:** frozen data (`sprint_commitments`, `sprint_outcomes`) wins over current estimates; removed tasks use the committed estimate, else the current one; a task's last scope change decides "removed". An active sprint is live (no carried-over). Listed tasks are read natively so deleted ones still appear with `deleted: true`. Jira-imported sprints without snapshots answer `null`, never 0.
- **Workload history** reuses `AllocationLoad` but reads `AllocationRepository.findHistorySpans` (no lifecycle or membership filter): a non-`ACTIVE` project counts only before the day of `projects.closed_at` (V26), and former members with a project allocation in the range are listed (`currentMember: false`).
- **`projects.closed_at`** is when the project left `ACTIVE`: PMP-63 must set it on ACTIVE → COMPLETED/ARCHIVED, keep it on COMPLETED → ARCHIVED and clear it when the project becomes `ACTIVE` again.
- **Sprint history (PMP-169)** is paginated, newest first (`completedAt` desc nulls last, `id` desc).

## Project health (R24, PMP-57)

**`docs/project-health-docs.md` is the project health contract** (the Overview card, the workspace cards' batch, signals, label rules, frontend flows, decisions). Change the code and that file in the same PR. Everything lives in `health/`.

- **Nothing is stored; every signal is read through its page's own code**, so the counts match: overdue tasks = `ProgressReportRepository.overdueCount` (same rule as `overdueOnly`), conflicts = `ScheduleService.conflicts`, overdue milestones = `MilestoneService.list`, overallocation = `WorkloadService.card`, sprint = `SprintService.activeSprintStatus` (points, working days, UTC today, as the Burndown page; the assistant's priorities read it too). Change a rule there, never a copy here.
- **The label is the pure `ProjectHealth.of(lifecycle, signals)`**; test rule changes there. COMPLETED / ARCHIVED projects get their state as the label, `signals: null`, and no queries.
- **Overallocation only for `WorkloadService.scope == ALL`** (PM, PO, SM); for everyone else it is `null` and never reaches their label. Non-members, workspace admins included, get 404.
- **The batch (`/workspaces/{id}/projects/health?ids=`, max 100) loops the same `compute`** over the caller's memberships, decided 9 Dec 2026 so a card's label can never differ from the Overview's; projects the caller is not in are left out silently.

## GitHub and calendar integrations (R28, PMP-58 / PMP-59)

**`docs/integrations-docs.md` is the integrations contract** (connect flow, webhook, links, auto-move, calendar feeds, GitHub App setup, errors, frontend flows, decisions). Change the code and that file in the same PR. Tables in `V31__integrations.sql`.

- **The webhook is an inbox.** `POST /api/v1/integrations/github/webhook` (permitAll) verifies `X-Hub-Signature-256` over the **raw** `byte[]` body with a constant-time compare, stores the delivery (unique `X-GitHub-Delivery` = idempotency) and answers 202; a scheduled worker processes it. GitHub never retries on its own, so never process inside the request or drop the payload before it is processed.
- **No App private key.** Connecting proves repository access with GitHub user authorization during install: the `code` is exchanged for a user token that is used once and never stored. Secrets (`GITHUB_*`) come only from environment variables. The allowed repositories travel in a 10-minute JWT (`token_use=github_connect`); `JwtService.isValid` refuses **every** token with a `token_use` claim, so no purpose token can authenticate HTTP.
- **Auto-move reuses the board move core** in `TaskApiService` (lock, `TaskStatusHistoryService.record`, position, unblocking), never a parallel status write. Its actor is the assignee with the name `GitHub (PR #n) - <name>`, or no id when unassigned (`task_history.actor_id` is nullable since V31). It moves subtasks too (before the tasks of the same PR), and skips tasks already in `DONE` and tasks with open subtasks or open blockers (no one can confirm); those last two publish `TaskAutoMoveSkipped`, which tells the watchers (`GITHUB_MOVE_SKIPPED`, V34).
- **Commits are linked by their message; by their branch too only when the project turned `githubBranchCommits` on** (off by default, V34, switched with `autoMove` on the same PATCH, audited `GITHUB_BRANCH_COMMITS_CHANGED`). The branch comes from the push's `ref` (`refs/heads/` only).
- Only keys of the connection's own project are linked (`TaskKeyExtractor` is pure; test changes there). Events for non-`ACTIVE` projects or archived workspaces are ignored.
- **Calendar feed tokens** go through `OpaqueTokens` (hash only; the URL is shown once). Every download re-checks access; a project feed needs `CALENDAR_FEED`, a read-only project gives an empty calendar. Every path that takes someone out of a project or workspace deletes their project feeds (`CalendarFeedRepository.deleteInProject` / `deleteInWorkspace`), next to the `unassignIn...` calls.
- Never put a feed token or URL, a GitHub `code` or token, or a webhook payload into a log, audit entry, notification or task history.

## Comments, mentions and task history (R10, R26)

Contracts: `docs/comments-docs.md`, `docs/mentions-docs.md` (also the rich-text format) and `docs/task-history-docs.md`. Change the code and the matching file in the same PR. Both tables are in `V11__task_history.sql`.

- **Rich text is TipTap JSON, checked by `common/richtext/RichTextParser`**: an allow-list of nodes and marks, `http`/`https`/`mailto` links only, mentions as `{kind, id, label}`. It refuses anything else (`400 INVALID_RICH_TEXT`) and stores a normalized copy; no HTML is ever stored. Comments, task descriptions and chat messages (PMP-137) all go through it. A new node, mark or attribute is a change to the parser and to mentions-docs §2. Descriptions saved before 4 Nov 2026 may still be plain text: code reading a stored description must tolerate that (see `TaskApiService.storedDescription`).
- **Mentions go through `mention/services/MentionService.newlyMentionedUserIds(project, text, previous)`**, which compares with the previous text, checks only the new mentions (a non-member → `400 INVALID_MENTION`) and expands `@team` to its members in the project. Call it **before** writing anything, then publish `Mentioned` (or `TaskCommented` for a new comment) with the returned ids. The listener drops the author and non-members; never decide recipients in the producer. For responses, `MentionService.currentNames(texts)` gives the current names of every mentioned person and team in two queries (comments and retro cards use it; chat still has its own copy).
- **History has one writer: `task/services/TaskStatusHistoryService`** (the PMP-125 name is kept). Its writers are `MANDATORY`, so call them inside the action's transaction:
  - `record` for status moves (it also publishes `TaskStatusChanged`)
  - `recordChanges(task, TaskSnapshot before, TaskSnapshot after, actor)` for edits: take `TaskSnapshot.of(task)` before changing anything
  - `recordCreated`, `recordCommentDeleted`, `recordSubtaskAdded` / `recordSubtaskRemoved`, `recordRestored` for the rest
- **History is append-only and stores display snapshots.** `TaskHistoryEntry` is `@Immutable`; values are names, not ids; `actor_id` has no foreign key. Never store description or comment text, a token or a link. A new `TaskHistoryType` or `TaskHistoryField` needs a migration changing `ck_task_history_type` / `ck_task_history_field` and its row in task-history-docs §3.
- **Comments are soft-deleted but stay listed** as "Comment deleted" placeholders, so `TaskComment` has **no** `@SQLRestriction`: check `isDeleted()` and never return the body of a deleted comment. Only the author edits (with `COMMENT`); the author or `MODERATE_COMMENTS` (Project Manager only) deletes. Saving the same text is not an edit.
- Existing tests that read task history filter to STATUS entries, because every task now also has a CREATED entry.
- `GET /history` is newest first by default; `?order=oldest` (`task/api/TaskHistoryOrder`) reverses it. Like the task list, it uses `order`, never Spring's `?sort=`, which is dropped by `Pageables.withoutSort`.

## Project chat (R26 part B, PMP-137)

Contract: `docs/project-chat-docs.md`. V12 persisted the original chat; V42 adds named channels, one permanent General per project (database creation trigger), a composite message FK and per-membership/channel read cursors (membership trigger, cascade on removal). Legacy history is migrated without altering message IDs; it starts read, independent of bell notifications.

- Channel management needs member + EDIT_SETTINGS; reading member + VIEW_WORK; sending/editing/deleting uses existing COMMENT/ownership/MODERATE_COMMENTS rules. Archived channels and closed projects are read-only; personal read positions can still advance. Lifecycle locking serializes writes.
- Messages use `/topic/projects/{id}/chat/channels/{channelId}` and `/app/projects/{id}/chat/channels/{channelId}.send|edit|delete`. Metadata-only invalidation uses `/topic/projects/{id}/chat/channels`. Legacy paths resolve only to General. REST history/management/read endpoints are in the contract.
- The socket has its own credential: POST /api/v1/chat/socket-token, purpose-limited 2-minute JWT, accepted only on STOMP CONNECT. The interceptor checks allowlisted destinations, channel/project ownership and membership at subscription and each outbound delivery. Service rechecks write permission, active project/channel and scoped message ID.
- Same rich-text and mention validation as before; no HTML. `ProjectChatMentioned` now carries stable channel and message IDs; `MENTIONED` preferences unchanged. New notification opens return CHAT and use app.notifications.chat-path for email. Refusals stay session-private on /user/queue/errors; maintain parity with REST errors.
- Read cursors are monotonic, count only non-deleted messages by others, exclude archived channels from aggregate badges. Use grouped queries in ChatReadRepository. `spring.task.execution.mode=force` remains necessary for SSE.

## Attachments (R25, PMP-30 / PMP-141 / PMP-33)

**`docs/attachments-docs.md` is the attachments contract** (endpoints, type rules, WebP compression, headers, errors, clean-up, decisions). Change the code and that file in the same PR. Table and history types are in `V14__task_attachments.sql`.

- **Upload is all or nothing, in `AttachmentService.upload`:** count and sizes first (5 files, 20 MB), then every file into a temporary file, typed by `FileTypeDetector` from its content and compressed by `ImageOptimizer`, and only then stored and saved. A `TransactionSynchronization` attempts deletion on confirmed rollback; unknown outcomes or failed deletions are handled by orphan cleanup. Keep it on any new path that stores files.
- **The type comes from the content, never the extension or `Content-Type`,** and the extension must belong to the detected type. A new allowed type is an `AttachmentType` value, a signature in `FileTypeDetector`, a migration changing `ck_task_attachments_file_type`, and a row in the doc's §3.1. Never allow HTML or SVG.
- **The user's file name is display text only** (`AttachmentFileNames`). On disk a file is named by its `storage_key` (a UUID) under `app.attachments.dir`, and `LocalAttachmentStorage.pathOf` refuses anything that is not a key. PNG/JPEG/WebP become `.webp` when that is smaller; GIFs are never converted.
- **A deleted task hides its attachments.** `TaskAttachment` has `@SQLRestriction`, but that does not cover its task: download, preview and delete load through `TaskAttachmentRepository.findLiveWithTaskById`, which checks `t.deletedAt is null` itself. Someone who cannot see the project gets the same 404 "Attachment not found." as for a missing id.
- **Permissions:** `VIEW_WORK` to list and download, `EDIT_TASKS` to upload and delete one's own, `MODERATE_COMMENTS` (PM) to delete anyone's. Delete is soft and writes `ATTACHMENT_REMOVED` (`TaskStatusHistoryService.recordAttachmentRemoved`).
- **Downloads** always send `Content-Disposition: attachment`, `nosniff`, `Content-Security-Policy: default-src 'none'; sandbox`; only `/preview` (images) is `inline`. The size limit lives twice: `AttachmentService.MAX_FILE_BYTES` and `spring.servlet.multipart.max-file-size`; both answer 413 `FILE_TOO_LARGE`. Change them together.
- **`AttachmentCleanupJob`** (04:10) removes rows deleted over 30 days ago, then stored files without a row, then stale temp files, never touching files younger than a day. Its two queries are native on purpose (they must see soft-deleted rows).
- Deployment: local storage is the default (`ATTACHMENTS_STORAGE=local`). The `sprintory-attachments` volume is required for temporary upload files even in S3 mode. `ATTACHMENTS_STORAGE=s3` selects `S3AttachmentStorage` using the AWS SDK default credentials chain, a dedicated bucket, and object keys `attachments/ab/cd/<uuid>`. No schema/API changes. See `docs/s3-storage-docs.md` for setup, verified offline migration, backup and rollback. Never switch providers without copying and verifying all DB-referenced files, including deleted rows. The nightly cleanup only considers the selected provider and exact key layout. Never make the bucket public or put credentials in the repository.

## Project files, avatars and logos (R25 extension)

**`docs/project-files-docs.md`** (files of a project, attached to tasks and sprints without re-uploading) and **`docs/images-docs.md`** (user avatars, project and workspace logos) are the contracts. Change the code and the matching file in the same PR. Schema in `V34__feedback_fixes_and_project_files.sql`.

- **Every stored file goes through `attachment/services/FileUploads`** (`prepareFile` / `preparePicture`, `store`, `discard`): temp file, type from content, WebP, delete on rollback. Never write to `AttachmentStorage` from a new path directly.
- **Every table holding a storage key must be in `TaskAttachmentRepository.findAllStorageKeys`**, or `AttachmentCleanupJob` deletes its files after a day. Replaced or removed avatars and logos rely on exactly that: only the key column changes.
- **Project files live in `AttachmentService`** (no separate service), with their own `ProjectFileController`. Changes check `EDIT_TASKS`, then lock the project's lifecycle (`ProjectAccess.requireWritable`), then the file row (`ProjectFileRepository.lockById`); rename and delete also need the uploader or `MODERATE_COMMENTS`. Deleting a file removes its `task_project_files` rows, writes `PROJECT_FILE_DETACHED` on each live task and audits `PROJECT_FILE_DELETED`. A task's attachments list merges both kinds (`source`).
- **`User.avatarKey`, `Project.logoKey`, `Workspace.logoKey` are `updatable = false`** and change only through their repositories' `setAvatarKey` / `setLogoKey` update queries, so no other save of those entities writes back a stale key. Every picture GET answers the same 404 "Image not found." for "none" and "not allowed"; avatars are visible only to people sharing a workspace (`WorkspaceMemberRepository.shareWorkspace`).

## Audit log (R05)

**`docs/audit-log-docs.md` is the audit log contract** (endpoints, the action catalogue, frontend flows, decisions). Change the code and that file in the same PR.

- **Entries are written by a direct call, inside the action's own transaction:** `AuditLogService.record(workspace, actor, action, target, project, changes...)`, after the change succeeded. It is `Propagation.MANDATORY`, so a rollback removes the entry and a call outside a transaction fails. Refused actions therefore leave nothing.
- **Log only real changes.** Return before `record` on a no-op (same name, same roles, someone already a member). Every service test checks both "entry written" and "no entry when refused or unchanged".
- **Take snapshots before deleting or renaming.** Names are stored on the entry (`AuditTarget.user/team/project/task/...` builds them); `actor_id` and `project_id` have no foreign key on purpose, so entries outlive people and projects. Only `workspace_id` cascades.
- **Never put a token, password or link into an `AuditChange`.**
- The log is append-only: `AuditLogEntry` is `@Immutable`, and there is no update or delete endpoint. Reading needs `WorkspaceAccess.requireAdmin` (workspace admins only; archived workspaces stay readable).
- **A new `AuditAction` needs a migration** changing `ck_audit_log_entries_action`, plus a row in the doc's §4. `TASK_RESTORED` already exists for PMP-131.
- Security events have no workspace: `recordInAllWorkspacesOf(subject, ...)` writes one entry per workspace of the person. Repeated failed logins are counted in memory by `security/auth/services/LoginFailureTracker`, which writes in its own transaction (`REQUIRES_NEW`) because `login` has none; any failure there is swallowed so the 401 never changes.
- Cascaded removals are not logged separately (leaving a workspace writes one `MEMBER_LEFT`, not one entry per team and project).

## Notifications (R27)

**`docs/notifications-docs.md` is the notifications contract** (endpoints, the SSE stream, the event catalogue, preferences, watching, email delivery, decisions). Change the code and that file in the same PR.

- **Observer pattern, unlike the audit log.** A producer publishes one event record from `notification/events/` with `ApplicationEventPublisher`, after the change succeeded and inside its transaction (`TaskAssigned`, `TaskStatusChanged`, `ProjectMemberAdded`, ...). It never decides who is told. `notification/services/NotificationListener` does: it drops the actor, keeps only current project members, applies each recipient's preferences and does the auto-watch. Publish only real changes (same assignee, same roles: nothing). Comments and mentions publish `TaskCommented` and `Mentioned` (see "Comments, mentions and task history" below); sprints publish `SprintStarted` / `SprintCompleted` / `SprintCancelled`, and `SprintReminderJob` publishes `SprintOverdue` daily (Scrum Masters only); retros publish `RetroOpened` / `RetroClosed` / `RetroMentioned`; see the doc's §15.
- **What a notification points to comes from `NotificationSubject`** (workspace, project, task, sprint, actor; snapshots are copied by `NotificationService.create`). Build it with a factory (`task`, `sprint`, `project`, `workspace`, `system`). Opening answers `TASK`, `SPRINT`, `PROJECT` or `NONE` in that order of precedence; sprint and retro notifications use `NotificationSubject.sprint` so the bell opens the sprint page.
- **Everything is written in the action's transaction** (`NotificationService.create` is `MANDATORY`), so a rollback removes the notification and its queued email. The live push happens only after commit (`@TransactionalEventListener(AFTER_COMMIT)` in `NotificationStreamService`).
- **Status changes all go through `TaskStatusHistoryService.record`**, which publishes `TaskStatusChanged`. A new path that moves a task between columns must call it.
- **Watchers:** every path that takes someone out of a project or workspace must delete their `task_watchers` rows (`TaskWatcherRepository.deleteInProject` / `deleteInWorkspace`), next to the `unassignIn...` call. Those two deletes are native SQL on purpose: they must include soft-deleted tasks.
- **The SSE stream request must never query the database.** Open-in-view keeps that request's EntityManager, and any connection it borrows, for the whole life of the stream (10 minutes); one query would pin a pooled connection per open bell. That is why the first count is read on `applicationTaskExecutor`. `SecurityConfig` permits `DispatcherType.ASYNC` so a stream's end does not log a failed 401; keep it.
- **Notification emails go through the outbox, never `EmailService`.** `NotificationEmails` renders and `EmailOutboxService.enqueue` queues inside the action; `EmailOutboxWorker` sends every 15 s outside any transaction and retries (1 min … 6 h, then `FAILED`). Verification, reset and invitation emails stay on `EmailService`, sent inline (their 503 behaviour is part of R01/R02).
- **Never put a full comment, a token or a link with a token into a notification or its email.** Text comes from `NotificationMessages`; excerpts are at most 200 characters.
- **A new `NotificationType` or `NotificationCategory` needs a migration** changing `ck_notifications_type` or `ck_notification_preferences_category`, plus its row in the doc's §5/§6 and a subject in `NotificationEmails.subjectLine` (the `switch` has no default, so the compiler asks for it). Defaults and the locked flag live on `NotificationCategory`; only switches that differ from the default are stored.
- Retention is 90 days (`app.notifications.retention-days`), cleaned nightly at 03:50 and 03:55.

## Error response contract

One JSON shape (`docs/api-conventions.md` §4), produced from three places that must stay in sync: `exceptionHandler/ExceptionHandler` for anything thrown inside MVC, `AppAuthenticationEntryPoint` for 401, `AppAccessDeniedHandler` for 403. `ErrorCode` is the stable machine-readable vocabulary — add to the enum rather than inventing strings.

The advice class is literally named `ExceptionHandler`, which shadows the annotation, so every handler method uses the fully-qualified `@org.springframework.web.bind.annotation.ExceptionHandler`. Keep that; do not rename the class to work around it.

Bad credentials and unknown email return an **identical** body on purpose — the response must never reveal whether an address is registered. Same principle in `docs/api-conventions.md` §5: a project that does not exist and one the user cannot see both return 404.

Services should let their exceptions propagate; the advice maps them.

## Slack integration (R28)

**`docs/slack-docs.md`** is the contract. The feature lives in `slack/{controllers,dto,models,repositories,services,exceptions}`.

- V35 creates Slack connections, OAuth state and the message outbox; V36 adds encrypted bot credentials and the file switch; V37 adds the file outbox. V34 belongs to project files/avatars/logos.
- Webhook URLs and bot tokens are encrypted with AES-GCM; never expose or log them. The 32-byte Base64 key is stable across deployments. OAuth requires an HTTPS frontend redirect.
- Every new event must be queued inside the action's transaction. The independent workers send after commit, with bounded retries, generation fencing and sanitized failure notifications; never call Slack from a task/file mutation transaction.
- `AttachmentService` queues new project-wide files and cancels pending shares on deletion in that same transaction. `StoredProjectFileSource` reads only live, project-scoped records via `ProjectFileRepository` and `AttachmentStorage`; the 20 MB limit and temporary-file cleanup are shared with attachments. File sync is opt-in; task attachments, avatars, logos, old files and deletion mirroring are excluded.
- Use `app.notifications.task-path` and `app.notifications.project-path` for links. Keep native SQL for atomic outbox claims, fencing and bulk queue transitions; use Spring Data for channel settings and ordinary project-file lookup.

## API documentation (Swagger)

springdoc generates it from the controllers: Swagger UI at `/swagger-ui.html`, JSON at `/v3/api-docs`. **Dev only**: `application-prod.properties` switches both off. It shows the shape of each endpoint; the `docs/*-docs.md` contracts stay the source for rules, permissions and error codes.

- **Every new endpoint needs `@Operation(summary = "...")`**, one line, with who may call it in brackets when that is narrower than any member. `OpenApiDocsIntegrationTest` fails without it.
- A new controller needs `@Tag(name = "...")` naming a group listed in `config/OpenApiConfig.groups()` (description, contract link and page order live there, never on the controller).
- A 201 or 202 set through `ResponseEntity` is invisible to springdoc: add `@ApiResponse(responseCode = "201", useReturnTypeSchema = true)`. `ResponseEntity<Void>` is shown as 204 automatically.
- Endpoints open without login need an empty `@SecurityRequirements` (no lock); file downloads declare a binary `@Content` with `mediaType = "*/*"`: Swagger sends that as `Accept`, and a narrower type would turn our JSON errors into a misleading 401.
- `OpenApiConfig` documents `Pageable` as `page` and `size` only, and names nested types after their parent (`WorkloadResponse.Person`), because equal simple names would overwrite each other.

## Conventions in this codebase

- Packages are grouped by feature, then by kind: `user/{models,repositories}`, `workspace/{models,repositories,services,controllers,dto,exceptions}`, `team/{models,repositories,services,controllers,dto}`, `project/{models,repositories,services,controllers,dto,exceptions,strategy}`, `task/{models,repositories,services,controllers,dto,api}`, `search/{controllers,dto,services,repositories}`, `sprint/{models,repositories,services,controllers,dto,exceptions}`, `retro/{models,repositories,services,controllers,dto,exceptions}`, `milestone/{models,repositories,services,controllers,dto,exceptions}`, `allocation/{models,repositories,services,controllers,dto,exceptions}`, `report/{controllers,dto,services,repositories}`, `health/{controllers,dto,services}`, `github/{models,repositories,services,controllers,dto,exceptions}`, `calendar/{models,repositories,services,controllers,dto,exceptions}`, `audit/{models,repositories,services,controllers,dto}` (plus `BaseEntity`/`AuditorProvider` at its root), `notification/{events,models,repositories,services,controllers,dto,email}`, `comment/{models,repositories,services,controllers,dto}`, `mention/{services,controllers,dto,exceptions}`, `chat/{models,repositories,services,controllers,dto,events,websocket}`, `attachment/{models,repositories,services,controllers,dto,exceptions,storage}`, `common/` for cross-feature helpers (`PageResponse`, `Pageables`, `richtext/`, `dto/UserRef` for `{id, name}` of a person, `SlidingWindowRateLimiter` for in-memory per-key limits), `security/auth/{models,repositories,services}`, `security/{config,handlers,jwt,oauth2,userdetails,exceptions}`. Put a new class in the matching subfolder rather than at the package root.
- **Edit the existing class rather than adding a parallel one.** Do not create `GlobalExceptionHandler` next to `ExceptionHandler`, or a `*V2`.
- Entities extend `audit/BaseEntity` for the four audit columns. `AuditorProvider` stamps `system` for anonymous and unauthenticated writes. Event-like rows with their own `Instant` timestamp do not (`AuditLogEntry`, `TaskHistoryEntry`, `Notification`, `TaskWatcher`, `EmailOutboxMessage`).
- `@Value` on a **`final`** field combined with `@RequiredArgsConstructor` silently produces a constructor with no parameter annotation and fails at startup. Use a non-final field or write the constructor explicitly.
- **Jackson 3**: `tools.jackson.databind.ObjectMapper`, not `com.fasterxml.jackson.databind`. Annotations are still `com.fasterxml.jackson.annotation`. `JacksonException` is unchecked, so no `throws` clause is needed. `jjwt-jackson` drags in Jackson 2 as well; the two coexist in different packages.
- **No primitive fields (`boolean`, `int`, …) in request DTOs.** Jackson 3 rejects a missing or `null` value for a primitive with 400 "Malformed request body". Use the wrapper type (`Boolean`) and default it in the record's compact constructor, as `UpdateTaskRequest` and `LoginRequest` do.
- **Users have no role** (decided 23 Oct 2026). Roles are per workspace, on `WorkspaceMember`: the creator of a workspace is its `WORKSPACE_ADMIN`, invitees join as `WORKSPACE_MEMBER`. Logins carry no authorities, so `hasRole(...)` / `@PreAuthorize` role checks never match — check roles in the service through `WorkspaceAccess` and, inside a project, permissions through `ProjectAccess`.
- Emails are stored trimmed and lower-cased with **`toLowerCase(Locale.ROOT)`** — a Turkish default locale turns `I` into a dotless `ı`. Every place that normalizes an email does it this way; keep it so.
- `Role` is `{WORKSPACE_MEMBER, WORKSPACE_ADMIN}` and is used only by `WorkspaceMember`; project roles are the separate `ProjectRole`. `Provider` is `{LOCAL, GOOGLE}`.
- The 8-character password minimum has **no backstop in the service layer** — it belongs on the request DTOs as `@Size(min = 8)`.
## Report exports (PMP-56 / PMP-180)

**`docs/report-exports-docs.md` is the export API/implementation contract.** Keep it synchronized with the code. Export only authorized report DTOs through `report/export/`; Time reuses its own SQL and permissions with export-specific unpaging/own-user enforcement. No report files persisted and no S3 calls. `REPORT_EXPORTED` audit requires V27. Exports are bounded and generated before returning bytes. Frontend PR #59 already expects the implemented paths and filters; do not modify it as part of this backend task.

## AI Assistant foundation

The shared contract is `docs/ai-docs.md`. Pure `ai.engine.InsightRule` implementations return immutable insights with factors and permitted sources; register them as beans and supply calculator snapshots through `InsightContext`. `InsightService` evaluates in one repeatable-read transaction; workload rules must declare `requiresWorkload()`. Dismissals are personal and keyed by canonical fact fingerprints; the V38 membership foreign key cascades cleanup when a member leaves. Do not execute actions or add LLM calls in rules. The Assistant Swagger group covers the list and dismissal endpoints.

## Suggested priorities (PMP-197)

**`docs/ai-docs.md` §12 is the contract** (which tasks, factors, bands, order, endpoint, actions, what brings a dismissed suggestion back, frontend flows). Change the code and that section in the same PR.

- **All scoring lives in the pure `ai/engine/PriorityRule`**: `score` gives every open task in suggested order, and `evaluate` keeps the mismatches as insights. The endpoint (`InsightService.priorities`), the insights and the `get_suggested_priorities` tool all use it; never score anywhere else. Changing a weight, points or a band means raising `VERSION`.
- **It only suggests raising a priority** (bands 60 / 45 / 30 / 15); both differ from the Jira story on purpose, see §12.10.
- **A blocker never ranks below what it blocks** (`priority-v2`): it takes over the own score of the most urgent open task it blocks (the eighth factor), and on equal scores fewer open blockers come first.
- **The AI order (§12.12) is a separate, tool-free model call** in `ai/services/PriorityOrderService` / `PriorityOrderModel`: the top 30 of the score order, re-ordered from titles and descriptions, stored in `ai_priority_orders` (V43) and reused while the fingerprint of the facts sent is unchanged. Every refusal or failure answers the score order; the server keeps listed blockers first whatever the model says. The page and `get_suggested_priorities` share it. Change `PriorityOrderModel.RULES` or the `Input` record → raise `ORDER_VERSION`. It may reason (`AI_ORDER_REASONING_EFFORT`) because it sends no tools; the DB is only touched through `AssistantTransactions`, never across the call.
- **The insight key leaves out the days since creation**, or every dismissal would end the next day. A new factor must decide whether it belongs in the key's facts.
- **`InsightContextLoader` reads the facts with a fixed number of queries.** It works out blockers from the open tasks and links it has already loaded: do not use `BlockedStateService.openBlockers` for a whole project, its query took up to 17 s with 1,000 task ids. `PriorityIntegrationTest` keeps 1,000 open tasks under 2 s.
- A new action type needs an entry in `InsightService.ACTIONS`, or it is silently dropped.


## Delay risks and bottlenecks (PMP-198)

- Contract: `docs/ai-docs.md` §13. `DelayRiskRule` and `BottleneckRule` are pure, use the same local date as priorities, and never write project data. An overdue open task has a minimum score of 40; WARNING = 40, CRITICAL = 70.
- `RiskFactsLoader` loads caller-scoped facts in bulk. `TaskRiskService` calculates task markers without depending on `InsightService` or `InsightContextLoader` (avoid the MilestoneService / TaskApiService dependency cycle).
- Keys use stable underlying facts and severity, not the clock-dependent score or display values. The shared compact agent projection returns the subject as first source. Keep private workload data scoped; keep full explanations on the insights endpoint.
- Regression tests cover stable keys, overdue tasks, real status history and the 1,000-task service performance budget.

## AI agent (PMP-196)

Contract: `docs/ai-docs.md` §6 (tools), §7 (proposals) and §11 (agent, limits, budget, workspace settings). Change the code and that file in the same PR. Everything lives in `ai/agent/`; schema in `V39__ai_agent_foundation.sql`.

- **Spring AI 2.0 runs the loop** (`ChatClient` + `ToolCallingAdvisor`, OpenAI starter). `AI_PROVIDER` (`none` / `fake` / `openai`), `AI_API_KEY` and `AI_MODEL` (`gpt-6-luna`) come from the environment only; never log or return the key. `AI_REASONING_EFFORT` stays `none`: in Chat Completions, which Spring AI uses, that model refuses tools with any other value. `openai` with a missing key or model is "unavailable" (503 `AI_UNAVAILABLE`); the context must still start.
- **The entry point is `AgentService.answer`**, with this check order: `ProjectAccess.requireMember` (404 for non-members, workspace admins included; 403 without `VIEW_WORK`), workspace `ai_enabled` (409), provider (503), monthly budget (429 `AI_BUDGET_EXCEEDED`, checked once before the answer), then 30 per user per hour (429 `AI_RATE_LIMIT`), last so refused questions are not counted.
- **Limits:** 8 tool calls (Spring AI's limit) and 50 s (`app.ai.answer-timeout`, below Nginx's 60 s), both ending with a "found so far" answer. The answer runs on `applicationTaskExecutor` with the caller's security context; the HTTP thread only waits and **must not touch the database** (open-in-view would pin its connection for the whole wait). No transaction is open across an LLM call.
- **Tools** implement `AiTool` and call one service as the asking user, never a repository. `AiToolRegistry` fails at startup on a duplicate name, offers only tools whose permission the caller holds, and drops `WRITE` tools when the project is not `ACTIVE` or the workspace is archived. A tool calling an id-only service (`SprintService.get`, `MilestoneService.get`, `DependencyService.get`, the burndown) checks the result belongs to the context project. At most 50 items per result, sources as `InsightSource`. Invalid input goes back to the model as an error result, never a 400.
- **WRITE tools only store a `PENDING` proposal** (`ai_proposals`, 7-day expiry); nothing else changes until the user applies it (next section). Proposals reference `project_members` with `ON DELETE CASCADE`, so leaving deletes them; no clean-up code.
- **Usage:** one `ai_usage` row per LLM call (tokens, model, ids; never prompt, answer or tool text), saved by `AgentAdvisor`, which sits inside Spring AI's tool loop (order `ToolCallingAdvisor.DEFAULT_ORDER + 1`), right after each call in its own short transaction. `project_id` / `user_id` have no foreign key, so deletions never free budget.
- Workspace settings and usage (`/workspaces/{id}/assistant`) need the workspace admin role; a real change writes `AI_SETTINGS_UPDATED`. Tests use `FakeChatModel` (`AI_PROVIDER=fake`), never a real provider. A `ChatModel` must override `getOptions()` with `ToolCallingChatOptions`; Spring AI 2.0 ignores the deprecated `getDefaultOptions()`, and with plain options the tool loop is skipped without any error.

## Assistant chat and summaries (PMP-199)

- Contract: `docs/ai-docs.md` §14. V40 creates private conversations/messages, shared latest summaries, and independent per-user/project/kind generation cooldowns. Membership FK cascades delete private chat and cooldowns when someone leaves; shared summaries remain.
- `ConversationService` uses `AgentService.answer` with the last 20 authorized messages. Reserve a turn, release the DB transaction, call the agent, then atomically save both messages after rechecking membership and the lease. No provider failure saves a partial turn. Keep question and answer text out of logs/audit.
- **Proposals in the chat:** cards are `ProposalResponse` from `ProposalService.getAll` (one query per page), never a copy. Each question sends one status line per proposal of the history in the system message, marked as data; never append it to the assistant's messages, or the model copies the format and claims that something was applied. Deleting a conversation expires its `PENDING` proposals with one UPDATE; lock order is project, conversation, proposals.
- `AssistantTransactions` runs short DB work on its own bounded pool so an HTTP open-in-view session never pins a connection across the provider wait. The model uses the existing agent executor. Each turn stores the permissions its user had (`ChatVisibility`, never role names); losing one of them hides the turn, gaining permissions hides nothing.
- `SummaryPackLoader` uses report calculators and delay/bottleneck rules with workload disabled before loading/scoring. `SummaryModel` performs one bounded model call; `BasicSummary` is the pure fallback using the same pack. Key numbers/sources are server-owned. Weekly changes count distinct live top-level tasks with history events; new risks compare with the previous saved weekly baseline.
- Latest summaries are project-wide, with one per sprint. Cooldown is per caller/project/kind, independent of the last author. No domain work is changed; completed/archived projects retain these read-only assistant features.

## Applying proposals (PMP-200)

**`docs/ai-docs.md` §15 is the contract** (endpoints, the four task actions, confirmations, insight actions, errors, frontend flows, decisions). Change the code and that section in the same PR. Everything lives in `ai/agent/proposals/`; schema in `V41__ai_proposal_apply.sql`.

- **A new action is one `ProposalAction` bean** (unique `type`) plus a WRITE tool that calls `ProposalService.create`. It only translates an item into calls of existing services as the asking user: no repository writes and no rules of its own. Services do not run Bean Validation, so build the normal request DTO and check it with `TaskProposals.valid`.
- **Creating is a dry run**: the real services run in a transaction that is always rolled back, so wrong values and needed confirmations (`ConfirmationType`) are found without repeating a rule. Anything an action calls must therefore have no effect outside the transaction (no HTTP call, no file, pushes only after commit).
- **Lock order on apply: project, then proposal.** Removing a member locks the project and cascades into their proposals; the opposite order could deadlock.
- **Apply is all or nothing.** A refusal rolls back, and a second transaction stores `FAILED` with the reason (HTTP 200). `ProposalRefusedException.isRefusal` is the one list of exceptions that count as a refusal, and `AiToolCallback` uses it too: add a service's new exception there, or the proposal stays `PENDING` with a 500. Never call `ProposalService` inside another transaction; the one exception is `getAll`, which only reads and opens none of its own (the chat uses it for its cards).
- **`describe` runs again on apply** and its expected values must equal the stored ones. Put exactly the fields the item sends in there (as ids), also unchanged ones, or an apply undoes someone's newer edit. An item that only adds to a task (subtask, comment) gives the task's key and no values, so a deleted task is still noticed. Two items with values for the same subject are refused at creation.
- **"Via assistant"** is `audit/ChangeSource`, a thread-bound marker set only during the real apply and read by `TaskStatusHistoryService` and `AuditLogService`. Never pass it through service signatures, and never move that work to another thread.
- The stored JSON uses the records in `ProposalResponse` and the actions' `Item`s: renaming a field breaks proposals that are still pending.
- The model writes plain text; only `ProposalText` turns it into TipTap JSON (`@[7]` is a mention).
- `InsightProposals` applies only `SET_PRIORITY`, `RAISE_TASK_PRIORITY` and `REASSIGN_TASK`. Applying and insight actions use no LLM and work with the assistant turned off.


## Project planning and management proposals (PMP-201)

**`docs/ai-docs.md` §16 is the contract.** Typed management handlers/tools live in `ai/agent/proposals/management/`; the `MANAGEMENT_BATCH` wrapper delegates to a strict allowlist of existing typed handlers. No new migration: reuse V39/V41.

- Every write goes through the normal domain service as the caller, with project-bound IDs and a fresh permission check. Only the authorized `REOPEN_PROJECT` is offered in a closed project of an active workspace; none are offered in an archived workspace. Never bypass a service with direct repository writes.
- Complete cards use the existing rollback dry run; incomplete single-item cards record only required `preview.items[].inputs` choices/text. Apply accepts exactly those fields, rechecks them and the stored expected facts, then uses the normal service. Never accept arbitrary replacements for the immutable proposal parameters.
- Management batches are atomic and require all items; destructive operations are single and typed confirmation is checked again at Apply. Compound sprint/retro plans are bounded to 20 operations. Normal confirmation exceptions leave cards PENDING.
- `ChangeSource.ASSISTANT` still wraps only the real apply. Read lookups are bounded and project-scoped; no emails or other members' private time entries reach the model. The same normal services supply cycle/daily-limit/last-manager errors and allocation warnings.
