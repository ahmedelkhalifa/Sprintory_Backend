# Sprintory — GitHub and calendar integrations API contract (R28, PMP-58 / PMP-59)

**Status:** contract written before the code (11 Dec 2026) for the frontend (Aliaksandr, PMP-190). Backend: PMP-189 (Ahmed), branch `features/integrations-pmp-58`, not started. Acceptance testing: Amir (PMP-191). See [§13 Implementation status](#13-implementation-status).
**Applies to:** backend `/api/v1/projects/{projectId}/integrations/github/**`, `/api/v1/projects/{projectId}/tasks/{taskId}/github-links`, `/api/v1/integrations/github/webhook`, `/api/v1/calendar-feeds/**`, `/api/v1/projects/{projectId}/calendar-feed`, `/api/v1/ical/{token}.ics`, a new `pullRequest` field on `TaskResponse`, two new permissions, three audit actions, migration `V31__integrations.sql`.
**Related:** [Roles and permissions](./roles-docs.md), [Tasks](./tasks-docs.md) (board moves, subtasks, soft delete), [Board](./board-docs.md) (column categories, WIP limits), [Task history](./task-history-docs.md), [Notifications](./notifications-docs.md), [Audit log](./audit-log-docs.md), [Sprints](./sprints-docs.md), [Milestones](./milestones-docs.md), [Deployment](./deployment.md), [API and Git Conventions](./api-conventions.md) (error shape §4, private projects §5), [Requirements](./requirements.md) R28.

This document is the single reference for the GitHub and calendar integrations. The backend implements it, the frontend builds the Integrations settings, the task's GitHub section, the board badge and the Calendar feeds page against it, and acceptance testing checks it. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

The story: *"As a developer, I want to connect my GitHub repository and my calendar to the project, so that updates in those tools are reflected on the platform."*

Two independent integrations:

- **GitHub.** The platform has **one GitHub App** ("Sprintory"). A Project Manager installs it on a repository and connects that repository to the project. From then on GitHub sends the platform a message (a *webhook*) for every new branch, every push and every pull request (PR) change. Branches, commits and PRs that mention a task key such as `SPR-12` appear on that task. Merging a linked PR moves the task to Done.
- **Calendar.** A private, read-only **iCal feed**: a URL that the user adds to Google Calendar, Outlook or Apple Calendar ("subscribe by URL"). The calendar app downloads it every few hours, so due dates, sprints and milestones appear in the user's calendar.

Rules that apply to both:

- **Scrum and Kanban** work the same way. Kanban has no sprints, so its project feed has none.
- **Projects are private** ([API conventions §5](./api-conventions.md#5-private-projects-and-access-control)). Someone who cannot see the project gets `404`.
- **Read-only states:** in an archived workspace or a `COMPLETED` / `ARCHIVED` project:
  - GitHub events are **ignored** (nothing is linked or moved);
  - the project feed returns a calendar **with no events**;
  - connecting, disconnecting, the auto-move switch and creating a project feed answer `409`;
  - everything can still be read, and existing links stay visible.
- **Out of scope:** GitLab and Bitbucket, creating branches or PRs from the platform, GitHub Issues sync, comments from GitHub, two-way calendar sync, Google or Outlook sign-in for the calendar, meeting scheduling, editable feed contents.

### Who can do what

| Action | Not in the project | Workspace admin, not in the project | Viewer | Member/Developer | Scrum Master, Product Owner | Project Manager |
| --- | --- | --- | --- | --- | --- | --- |
| See the Integrations settings (3.1) | 404 | allowed | allowed | allowed | allowed | allowed |
| Connect / disconnect a repository, switch auto-move (3.2–3.5) | 404 | allowed | 403 | 403 | 403 | allowed |
| See a task's GitHub links and the board badge (3.6, `TaskResponse.pullRequest`) | 404 | 403 (no `VIEW_WORK`, like every task endpoint) | allowed | allowed | allowed | allowed |
| Create / regenerate / delete one's own project feed (5.3, 5.4) | 404 | 403 | 403 | allowed | allowed | allowed |
| Create / regenerate / delete one's own personal feed (5.2) | – | – | allowed | allowed | allowed | allowed |

Two new permissions ([roles-docs.md §2](./roles-docs.md#2-permission-matrix)):

| Permission | Who | Meaning |
| --- | --- | --- |
| **`INTEGRATION_MANAGE`** | Project Manager, **and every workspace admin** (also when not a project member) | Connect and disconnect GitHub repositories; switch auto-move on or off. |
| **`CALENDAR_FEED`** | every role except Viewer | Create, regenerate and delete one's **own** feed for this project. Also checked on every download of that feed. |

- The project response's `permissions` list contains these names; use them to show or hide buttons. The backend checks again on every request.
- The **personal** feed needs no project permission: it only contains the caller's own assigned tasks ([§6.1](#61-personal-feed)).

---

## 2. Endpoints at a glance

All paths are under `/api/v1`. Bodies are JSON in `camelCase`. Every endpoint needs the access-token cookie, **except the webhook (4.1) and the feed download (5.5)**, which are called by GitHub and by calendar apps.

| # | Method | Path | Request | Success | Permission |
| --- | --- | --- | --- | --- | --- |
| 3.1 | GET | `/projects/{projectId}/integrations/github` | none | `200` + `GitHubSettingsResponse` | project visible |
| 3.2 | POST | `/projects/{projectId}/integrations/github/authorize` | `{ "code": "…" }` | `200` + `GitHubAuthorizeResponse` | `INTEGRATION_MANAGE` |
| 3.3 | POST | `/projects/{projectId}/integrations/github/repositories` | `ConnectRepositoryRequest` | `201` + `RepositoryConnectionResponse` | `INTEGRATION_MANAGE` |
| 3.4 | DELETE | `/projects/{projectId}/integrations/github/repositories/{connectionId}` | none | `204` | `INTEGRATION_MANAGE` |
| 3.5 | PATCH | `/projects/{projectId}/integrations/github` | `{ "autoMove": false, "branchCommits": true }` (either or both) | `200` + `GitHubSettingsResponse` | `INTEGRATION_MANAGE` |
| 3.6 | GET | `/projects/{projectId}/tasks/{taskId}/github-links?page=&size=` | none | `200` + `PageResponse<GitHubLinkResponse>` | `VIEW_WORK` |
| 4.1 | POST | `/integrations/github/webhook` | GitHub's JSON, raw | `202` / `204` | none (signature) |
| 5.1 | GET | `/calendar-feeds` | none | `200` + `CalendarFeedsResponse` | logged in |
| 5.2 | POST / DELETE | `/calendar-feeds/personal` | none | `201` + `CalendarFeedCreatedResponse` / `204` | logged in |
| 5.3 | POST | `/projects/{projectId}/calendar-feed` | none | `201` + `CalendarFeedCreatedResponse` | `CALENDAR_FEED` |
| 5.4 | DELETE | `/projects/{projectId}/calendar-feed` | none | `204` | project visible |
| 5.5 | GET | `/ical/{token}.ics` | none | `200` `text/calendar` | none (the token) |

Also changed:

| Endpoint | Change |
| --- | --- |
| `TaskResponse` (task list, task, board cards) | new field `pullRequest` ([§3.7](#37-the-pr-badge-taskresponsepullrequest)) |
| `GET …/tasks/{taskId}/history` | a status move by GitHub has a special actor ([§4.5](#45-auto-move-on-merge)); `actor.id` may be `null` |
| `ProjectResponse.permissions` | may contain `INTEGRATION_MANAGE`, `CALENDAR_FEED` |
| `GET /workspaces/{workspaceId}/audit-log` | new actions `GITHUB_REPOSITORY_CONNECTED`, `GITHUB_REPOSITORY_DISCONNECTED`, `GITHUB_AUTO_MOVE_CHANGED`, `GITHUB_BRANCH_COMMITS_CHANGED` ([§8](#8-audit-log-and-notifications)) |

### Bodies

```jsonc
// GitHubSettingsResponse (3.1, 3.5)
{
  "configured": true,               // false when the server has no GitHub App settings: hide the Connect button
  "installUrl": "https://github.com/apps/sprintory/installations/new",
  "authorizeUrl": "https://github.com/login/oauth/authorize?client_id=Iv23li…",
  "autoMove": true,                 // project setting, default true (§4.5)
  "branchCommits": false,           // project setting, default false (§4.3)
  "canManage": true,                // the caller holds INTEGRATION_MANAGE and the project is writable now
  "connections": [ /* RepositoryConnectionResponse, active ones first by connectedAt, then disconnected ones newest first */ ]
}

// GitHubAuthorizeResponse (3.2)
{
  "connectToken": "eyJhbGciOi…",   // opaque to the frontend; valid 10 minutes; send it back in 3.3
  "repositories": [
    {
      "repositoryId": 812345678,     // GitHub's numeric id; never changes, even when the repo is renamed
      "fullName": "ahmed/sprintory-web",
      "private": true,
      "alreadyConnected": false      // true = already connected to THIS project (grey it out)
    }
  ]
}

// ConnectRepositoryRequest (3.3)
{
  "connectToken": "eyJhbGciOi…",   // required, from 3.2
  "repositoryId": 812345678         // required, one of the repositories of that connectToken
}

// RepositoryConnectionResponse
{
  "id": 4,
  "repositoryId": 812345678,
  "fullName": "ahmed/sprintory-web", // as it was when connected
  "url": "https://github.com/ahmed/sprintory-web",
  "connectedBy": { "id": 7, "name": "Ahmed Elkhalifa" },   // null if that account was deleted
  "connectedAt": "2026-12-11T10:15:00Z",
  "disconnectedAt": null             // set = "Repository disconnected"
}

// GitHubLinkResponse (3.6)
{
  "id": 91,
  "type": "PULL_REQUEST",            // BRANCH | COMMIT | PULL_REQUEST
  "title": "SPR-12 login page",      // branch name, first line of the commit message, or PR title
  "number": 12,                      // PR number; null for branches and commits
  "state": "MERGED",                 // PRs only: OPEN | CLOSED | MERGED; null otherwise
  "author": "ahmed-dev",             // GitHub login (or the commit's author name when GitHub gives no login)
  "url": "https://github.com/ahmed/sprintory-web/pull/12",
  "repository": "ahmed/sprintory-web",
  "repositoryDisconnected": false,   // true = show "Repository disconnected"
  "occurredAt": "2026-12-11T10:20:00Z"  // commit time, branch creation, or the PR's last state change
}

// TaskResponse.pullRequest (§3.7)
"pullRequest": { "number": 12, "state": "OPEN", "url": "https://github.com/ahmed/sprintory-web/pull/12" }  // or null

// CalendarFeedsResponse (5.1)
{
  "personal": { "createdAt": "2026-12-11T10:30:00Z" },    // null = no personal feed
  "projects": [
    { "projectId": 15, "projectName": "Mobile app", "projectKey": "MOB", "createdAt": "2026-12-11T10:31:00Z" }
  ]
}

// CalendarFeedCreatedResponse (5.2, 5.3)
{
  "url": "https://api.sprintory.example/api/v1/ical/q2V…Xw.ics",   // shown ONCE; the server keeps only a hash
  "createdAt": "2026-12-11T10:30:00Z"
}
```

---

## 3. GitHub: connecting a repository

### How connecting works

A connection proves two things: the person is a Project Manager (or workspace admin) here, **and** they have access to the repository on GitHub. The second part uses GitHub's own sign-in. The platform never stores a GitHub password or token.

1. In **Project settings > Integrations**, the PM clicks **Connect GitHub**. The frontend creates a random `state` value, saves `{state, projectId}` in `sessionStorage`, and opens:
   - `installUrl + "?state=" + state` the first time (the app is not installed yet on their account or organization), or
   - `authorizeUrl + "&state=" + state` when the app is already installed and they only want to pick another repository.

   Offer both, as "Install the GitHub App" and "I already installed it".
2. On GitHub, the PM installs the app on one or more repositories (or just approves). GitHub then sends the browser to the app's **Callback URL**, the frontend route `/integrations/github/callback?code=…&state=…` (plus `installation_id` and `setup_action`, which the frontend ignores).
3. The callback page checks that `state` matches the saved one (otherwise it shows "The GitHub sign-in could not be verified. Try again." and stops), takes the saved `projectId`, and calls **3.2** with the `code`.
4. The backend exchanges the `code` with GitHub for a short-lived token of this GitHub user, asks GitHub which installations of our app **this user** can access and which repositories of those installations they can see, forgets the token, and returns the list and a `connectToken`.
5. The PM picks a repository; the frontend calls **3.3** with the `connectToken` and the `repositoryId`, then goes back to the Integrations page.

A `code` works once and for about 10 minutes; the `connectToken` for 10 minutes. After that, the PM starts again from step 1.

### 3.1 Integrations settings

`GET /api/v1/projects/{projectId}/integrations/github`

- **Who:** any project member, and workspace admins. Allowed in read-only states.
- **Response `200`:** `GitHubSettingsResponse`. `canManage` is `false` for people without `INTEGRATION_MANAGE` and in read-only states.
- `configured: false` when the server has no GitHub App settings (a local setup without the env vars of [§9](#9-github-app-setup-and-configuration)); `installUrl` and `authorizeUrl` are then `null`.
- **Errors:** `401`; `404` "Project not found.".

### 3.2 Authorize with GitHub

`POST /api/v1/projects/{projectId}/integrations/github/authorize` with `{ "code": "…" }`

- **Who:** `INTEGRATION_MANAGE`. Workspace active, project `ACTIVE`.
- **Rules:**
  - `code` is required (`400 VALIDATION_ERROR`).
  - GitHub refuses the code (used, expired, wrong app): `400 GITHUB_AUTHORIZATION_FAILED`.
  - GitHub cannot be reached or answers with an error: `502 GITHUB_UNAVAILABLE`.
- **`repositories`:** every repository that is both in an installation of our app and visible to this GitHub user, sorted by `fullName` ignoring case. At most 100 per installation (GitHub's page size). An empty list means the app is not installed anywhere this user can see: show "Install the GitHub App on a repository first." with the install link.
- **Response `200`:** `GitHubAuthorizeResponse`. Nothing is stored.
- **Errors:** `400`; `401`; `403`; `404` "Project not found."; `409 WORKSPACE_ARCHIVED`; `409 CONFLICT` (read-only project); `502`.

### 3.3 Connect a repository

`POST /api/v1/projects/{projectId}/integrations/github/repositories`

- **Who:** `INTEGRATION_MANAGE`. Workspace active, project `ACTIVE`.
- **Rules:**
  - `connectToken` must be valid, unexpired, issued to **this user for this project**, otherwise `400 INVALID_TOKEN` "The GitHub authorization has expired. Connect again.".
  - `repositoryId` must be one of that token's repositories, otherwise `400 BAD_REQUEST` "This repository is not available. Connect again.".
  - At most **5 active connections** per project: `409 GITHUB_REPOSITORY_LIMIT_REACHED`.
  - The repository must not already be **actively** connected to this project: `409 GITHUB_REPOSITORY_ALREADY_CONNECTED`. A disconnected one can be connected again (a new connection; the old links keep their old one).
  - The same repository **may** be connected to other projects too (one repository for several projects is common). Each project only links its own task keys.
  - The checks run under the project row lock, so two requests at once cannot pass the limit.
- **Side effects:** audit entry `GITHUB_REPOSITORY_CONNECTED`.
- **Response `201`:** `RepositoryConnectionResponse`. Events from now on are linked; nothing from before the connection is imported.
- **Errors:** `400`; `401`; `403`; `404` "Project not found."; `409` as above, `WORKSPACE_ARCHIVED`, `CONFLICT`.

### 3.4 Disconnect a repository

`DELETE /api/v1/projects/{projectId}/integrations/github/repositories/{connectionId}`

- **Who:** `INTEGRATION_MANAGE`. Workspace active, project `ACTIVE`.
- **Effect:** the connection gets `disconnectedAt`. New events from that repository are ignored **for this project**. **Existing links stay** on their tasks, with `repositoryDisconnected: true`. The app stays installed on GitHub; uninstalling it is done on GitHub.
- **Side effects:** audit entry `GITHUB_REPOSITORY_DISCONNECTED`.
- **Response:** `204`. A connection that is already disconnected, missing, or of another project gives `404` "Repository connection not found.".
- **Errors:** `401`; `403`; `404`; `409 WORKSPACE_ARCHIVED`; `409 CONFLICT`.

### 3.5 Switch auto-move and branch commits on or off

`PATCH /api/v1/projects/{projectId}/integrations/github` with `{ "autoMove": false }`, `{ "branchCommits": true }` or both

- **Who:** `INTEGRATION_MANAGE`. Workspace active, project `ACTIVE`.
- Both fields are optional; a missing or `null` one stays as it is. A body with neither gives `400 BAD_REQUEST` "Send 'autoMove', 'branchCommits' or both.".
- Both are **project** settings (all its repositories):
  - **`autoMove`** ([§4.5](#45-auto-move-on-merge)) is on by default for every project, including projects created before this feature.
  - **`branchCommits`** ([§4.3](#43-task-keys)) is off by default for every project, so commits are linked by their message only until a Project Manager turns it on.
- **Side effects:** one audit entry per switch whose value changes (`GITHUB_AUTO_MOVE_CHANGED`, `GITHUB_BRANCH_COMMITS_CHANGED`). The same values answer `200` and write nothing.
- **Response `200`:** `GitHubSettingsResponse`.
- **Errors:** `400`; `401`; `403`; `404`; `409 WORKSPACE_ARCHIVED`; `409 CONFLICT`.

### 3.6 A task's GitHub links (task page)

`GET /api/v1/projects/{projectId}/tasks/{taskId}/github-links?page=0&size=20`

- **Who:** `VIEW_WORK`. Allowed in read-only states.
- Tasks **and subtasks** can have links. A soft-deleted task gives `404`; its links come back when it is restored.
- **Order:** newest `occurredAt` first, then newest id. Paging as everywhere ([API conventions](./api-conventions.md)): `size` 1–100, default 20; `?sort=` is ignored.
- **Response `200`:** `PageResponse<GitHubLinkResponse>`.
- **Errors:** `401`; `403`; `404` "Task not found.".

### 3.7 The PR badge (`TaskResponse.pullRequest`)

- Every `TaskResponse` (task list, single task, board cards) carries `pullRequest`: the task's **most recently changed linked PR** (by `occurredAt`), or `null` when it has none.
- The board card shows a small badge with its state: open (green), merged (purple), closed (grey), linking to `url`.
- Links of disconnected repositories still count.

### Error messages

Every error has the usual shape ([API conventions §4](./api-conventions.md)). Branch on `code`. The messages below are exact.

| Status, `code` | Where | `message` |
| --- | --- | --- |
| `400 VALIDATION_ERROR` | 3.2, 3.3, 3.5 | per field in `fieldErrors` |
| `400 GITHUB_AUTHORIZATION_FAILED` | 3.2 | "GitHub did not accept the authorization. Connect again." |
| `400 INVALID_TOKEN` | 3.3 | "The GitHub authorization has expired. Connect again." |
| `400 BAD_REQUEST` | 3.3 | "This repository is not available. Connect again." |
| `401 INVALID_WEBHOOK_SIGNATURE` | 4.1 | "Invalid signature." |
| `403 ACCESS_DENIED` | any, without the permission | "You do not have access to this resource." |
| `404 RESOURCE_NOT_FOUND` | 3.1–3.6 | "Project not found." |
| `404 RESOURCE_NOT_FOUND` | 3.4 | "Repository connection not found." |
| `404 RESOURCE_NOT_FOUND` | 3.6 | "Task not found." |
| `409 GITHUB_REPOSITORY_LIMIT_REACHED` | 3.3 | "A project can have at most 5 connected repositories." |
| `409 GITHUB_REPOSITORY_ALREADY_CONNECTED` | 3.3 | "ahmed/sprintory-web is already connected to this project." |
| `409 CONFLICT` | 3.2–3.5, project `COMPLETED` / `ARCHIVED` | "Project is read-only." |
| `409 WORKSPACE_ARCHIVED` | 3.2–3.5 | "Workspace is archived." |
| `502 GITHUB_UNAVAILABLE` | 3.2 | "GitHub could not be reached. Try again later." |

---

## 4. GitHub: events (the webhook)

### 4.1 The endpoint

`POST /api/v1/integrations/github/webhook`

Called by GitHub only, never by the frontend. No cookie, no CORS.

1. **Signature.** GitHub signs every delivery with the app's webhook secret: header `X-Hub-Signature-256: sha256=<hex HMAC-SHA256 of the raw body>`. The backend computes the same HMAC over the **exact bytes received** and compares in constant time. Missing or wrong signature, or no secret configured on the server: `401 INVALID_WEBHOOK_SIGNATURE`, and nothing is stored (criterion 8).
2. **Event filter.** `X-GitHub-Event` other than `create`, `push` or `pull_request` (for example `ping`, `installation`): `204`, nothing stored.
3. **Store.** The delivery is stored with its `X-GitHub-Delivery` id and the raw body, as `PENDING`. A missing or over-long (> 100 characters) delivery id gives `400` (GitHub always sends one). If that id is already stored, nothing happens (criterion 9: a delivery is processed once, also when someone presses "Redeliver" on GitHub).
4. **Answer `202`** at once. GitHub waits at most 10 seconds and does **not** retry failed deliveries by itself, so the work happens afterwards ([§4.2](#42-processing)).

### 4.2 Processing

- A background job picks `PENDING` deliveries every 5 seconds, oldest first, and processes each in its own transaction.
- A delivery whose processing fails is retried on the next runs; after 5 failed attempts it becomes `FAILED` with the error kept for the logs. It is never retried again.
- A delivery that concerns no active connection, or only read-only projects, becomes `IGNORED`.
- Deliveries are deleted 30 days after they arrive (nightly). GitHub offers redelivery for 3 days, so a deleted id is never sent again.
- Processing takes seconds, not minutes: a pushed commit appears on its task within about 10 seconds.

For each delivery: find every **active** connection of `repository.id`. For each such connection whose project is `ACTIVE` in an active workspace (criterion 11), link the keys of **that project only**.

### 4.3 Task keys

- A key is the project key, a hyphen and a number: `SPR-12`. Detection is **case-insensitive** (`spr-12`, `Spr-12` match) and the key must not be glued to other letters or digits (`XSPR-12` and `SPR-123` do not contain `SPR-12`). Separators such as `/`, `-`, `_`, space, `(`, `[` are fine: `feature/SPR-15-search` contains `SPR-15`.
- Searched in:

  | Event | Where |
  | --- | --- |
  | `create` (a branch) | the branch name |
  | `push` | each commit message (all lines); with `branchCommits` on, also the branch pushed to |
  | `pull_request` | the PR title and description |

- **`branchCommits`** (project setting, off by default, 3.5): every new commit pushed to a branch whose name holds a key is linked to that task too, even when its message has no key. A commit "SPR-13 fix" pushed to `feature/SPR-12-login` is linked to both. Pushes to a branch without a key (such as `main`) and tags work as before. Merging the branch into `main` links nothing again: GitHub marks those commits as not new (`distinct: false`), and they are skipped.

- Only keys of the connection's project are used; a key of another project, a number that does not exist, or a deleted task is ignored without an error (criterion 5). A key found several times in one item links once.
- Tasks and subtasks can be linked (subtasks share the project's key numbers).

### 4.4 Links

One link per task, type and GitHub item (unique), so a repeated event updates the link instead of adding another.

| Event (`X-GitHub-Event` / action) | Link | `title` | `author` | `occurredAt` |
| --- | --- | --- | --- | --- |
| `create` with `ref_type: branch` | `BRANCH`, one per branch name and repository | branch name | the person who created it | received time |
| `push` | `COMMIT`, one per commit (by its SHA); commits GitHub marks as not new (`distinct: false`) are skipped | first line of the message, max 500 characters | commit author's GitHub login, else their name | commit time |
| `pull_request` `opened`, `reopened` | `PULL_REQUEST`, one per PR, state `OPEN` | PR title | PR author | event time |
| `pull_request` `closed`, not merged | state `CLOSED` | PR title | PR author | event time |
| `pull_request` `closed`, merged | state `MERGED`, then auto-move ([§4.5](#45-auto-move-on-merge)) | PR title | PR author | merge time |

- On every `pull_request` event, **every existing link of that PR** also gets the new state and title, even on tasks whose key is no longer in the title, so badges never show a stale state.
- Other `pull_request` actions (`edited`, `synchronize`, review events, …) are ignored.
- Tag creation (`create` with `ref_type: tag`) and branch deletion are ignored.
- Links never write task history and send no notifications. A merged PR that moves a task does (§4.5).

### 4.5 Auto-move on merge

When a PR becomes `MERGED` and the project's `autoMove` is on, each linked task and subtask moves to the **first column of category `DONE`** (lowest position), a task placed last in that column, **unless**:

| Case | Result |
| --- | --- |
| auto-move is off for the project (criterion 7) | not moved |
| the task is already in a `DONE`-category column (criterion 7) | not moved |
| the task has **open subtasks** | not moved: a person would have to confirm (`OPEN_SUBTASKS_CONFIRMATION_REQUIRED` in a manual move), and nobody is there to. Its watchers get `GITHUB_MOVE_SKIPPED` |
| the task has **open blockers** (dependencies) | not moved, for the same reason (`BLOCKED_TASK_CONFIRMATION_REQUIRED`). Its watchers get `GITHUB_MOVE_SKIPPED` |

- **Subtasks move too.** They have no subtasks and no dependencies, so they never need a confirmation. A subtask is not a board card, so only its column changes.
- **Subtasks are moved before tasks.** When one PR names both a task and its subtasks, the subtasks reach `DONE` first, so they no longer hold the task back.
- **`GITHUB_MOVE_SKIPPED`** ([notifications-docs §5](./notifications-docs.md#5-event-catalogue)) goes to every watcher of the task, the assignee included (nobody acted, so nobody is left out), and says why: *PR #12 was merged, but MOB-42 "Fix login" stayed in In Review: blocked by MOB-40 and 2 subtasks are not Done*. It writes no task history.

The PR link appears in every case; a task that was not moved can be moved by hand.

The move is a normal board move ([tasks-docs](./tasks-docs.md)), so it:

- takes the project row lock;
- writes a `STATUS` history entry and notifies watchers (`TASK_STATUS_CHANGED`);
- never respects WIP limits as a block (they are soft; no warning is returned to anyone);
- unblocks tasks this one was blocking, as a manual move would (`TASK_UNBLOCKED`).

**The actor** of the history entry and of the notification:

| Task | `actor.id` | `actor.name` |
| --- | --- | --- |
| has an assignee | the assignee's id | `GitHub (PR #12) - Damir Gabaidullin` |
| no assignee | `null` | `GitHub (PR #12)` |

- The task page shows the name as it is; when `actor.id` is `null` show a GitHub icon instead of an avatar.
- The notification text is "GitHub (PR #12) - Damir Gabaidullin moved MOB-42 "Fix login" from In Review to Done". As always, the actor is not notified, so **the assignee gets no notification** for their own merged PR; other watchers do.

---

## 5. Calendar feeds: endpoints

Each user has **at most one personal feed** and **at most one feed per project**. A feed is a URL with a secret token in it: whoever has the URL can read the feed, without signing in. The page must say **"Keep this link private."**

The server stores only a hash of the token, so **the URL is shown only once**, right after creating or regenerating it. To get the URL again, regenerate (the old one stops working).

### 5.1 My feeds

`GET /api/v1/calendar-feeds`

- **Who:** any signed-in user. Only the caller's own feeds.
- **`projects`:** the caller's project feeds of projects they still can see, sorted by project name ignoring case. Never the URLs.
- **`createdAt`** is when the **current** link was created: regenerating resets it.
- **Response `200`:** `CalendarFeedsResponse`.

### 5.2 Personal feed: create, regenerate, delete

`POST /api/v1/calendar-feeds/personal` and `DELETE /api/v1/calendar-feeds/personal`

- **Who:** any signed-in user.
- **POST** creates the personal feed, or **regenerates** it if it exists: a new token replaces the old one, and the old URL answers `404` at once (criterion 14). Response `201` + `CalendarFeedCreatedResponse`.
- **DELETE** removes it; the URL answers `404`. Response `204`; `404` "Calendar feed not found." if there is none.

### 5.3 Project feed: create or regenerate

`POST /api/v1/projects/{projectId}/calendar-feed`

- **Who:** `CALENDAR_FEED` (every role but Viewer; criterion 16). Workspace active, project `ACTIVE`.
- As 5.2: creates, or regenerates the caller's feed of this project.
- **Response `201`:** `CalendarFeedCreatedResponse`.
- **Errors:** `401`; `403`; `404` "Project not found."; `409 WORKSPACE_ARCHIVED`; `409 CONFLICT` "Project is read-only.".

### 5.4 Project feed: delete

`DELETE /api/v1/projects/{projectId}/calendar-feed`

- **Who:** the owner of the feed, if they can still see the project (any role, read-only states included).
- **Response `204`**; `404` "Calendar feed not found." if the caller has none here; `404` "Project not found.".

### 5.5 Download a feed (calendar apps)

`GET /api/v1/ical/{token}.ics`

- **No login.** The token is the credential. Calendar apps call this; people do not.
- **Response `200`**, `Content-Type: text/calendar; charset=utf-8`, an iCalendar (RFC 5545) document ([§6](#6-calendar-feeds-contents)).
- **`404`** for an unknown, regenerated or deleted token (criteria 14, 18), and for a **project** feed whose owner no longer has `CALENDAR_FEED` in that project (removed, or now only a Viewer; criterion 15).
- **`429 CALENDAR_FEED_RATE_LIMIT`** after 30 requests a minute for one token. Calendar apps fetch every few hours, so only a misbehaving client hits this.
- The body of an error is the normal JSON error shape; calendar apps only look at the status.

### Error messages

| Status, `code` | Where | `message` |
| --- | --- | --- |
| `403 ACCESS_DENIED` | 5.3, without `CALENDAR_FEED` | "You do not have access to this resource." |
| `404 RESOURCE_NOT_FOUND` | 5.3, 5.4 | "Project not found." |
| `404 RESOURCE_NOT_FOUND` | 5.2, 5.4 | "Calendar feed not found." |
| `404 RESOURCE_NOT_FOUND` | 5.5 | "Calendar feed not found." |
| `409 CONFLICT` | 5.3, project `COMPLETED` / `ARCHIVED` | "Project is read-only." |
| `409 WORKSPACE_ARCHIVED` | 5.3 | "Workspace is archived." |
| `429 CALENDAR_FEED_RATE_LIMIT` | 5.5 | "Too many requests for this calendar feed." |

---

## 6. Calendar feeds: contents

Every download is built from the database at that moment, with the owner's **current** access. Nothing is cached, so losing access to a project removes its events at the next refresh (criterion 15).

### 6.1 Personal feed

- **Events:** the due date of every live task and subtask **assigned to the feed's owner** that has a due date, in every project where the owner is still a member, the project is `ACTIVE` and its workspace is not archived (criterion 12). Done tasks are included (the date is history).
- Calendar name: `Sprintory: My tasks`.

### 6.2 Project feed

- When the project is `COMPLETED` or `ARCHIVED`, or its workspace archived, the feed is a valid calendar **with no events** (criterion 17).
- **Events** (criterion 13):
  - every sprint that is not `CANCELLED` and has dates, from its start date to its end date (inclusive);
  - every live milestone, on its target date;
  - the due date of every live task and subtask that has one.
- Calendar name: `Sprintory: <project name>`.

### 6.3 Events

| Item | Title (`SUMMARY`) | Days | Link (`URL`) |
| --- | --- | --- | --- |
| Task / subtask | `[SPR-12] Login page` | its due date | the task page |
| Sprint | `Sprint 3` (the sprint's name) | start date to end date | the sprint page |
| Milestone | `Milestone: Beta release` | its target date | the milestone page |

- **All-day events** (`DTSTART;VALUE=DATE`), so they never shift with time zones. As the format requires, the end date (`DTEND`) is the day **after** the last day.
- Every event has a stable `UID` (`task-42@sprintory`, `sprint-7@sprintory`, `milestone-3@sprintory`), so a changed date moves the event instead of adding a second one.
- The description repeats the project name and, for tasks, the current column.
- Links point to the frontend (`FRONTEND_URL` plus the routes in [§9.3](#93-configuration)).
- **Calendar apps refresh on their own schedule.** Google Calendar can take up to a day, Outlook and Apple a few hours. Changes are not instant; the page should say so.

---

## 7. Frontend flows (Aliaksandr)

### 7.1 Project settings > Integrations

1. Call 3.1. If `configured` is `false`, show "GitHub is not configured on this server." and stop.
2. **GitHub** card: the list of connections, active ones with a **Disconnect** button, disconnected ones greyed with "Repository disconnected" and their date. Hide every button when `canManage` is `false`.
3. **Connect GitHub** (shown while fewer than 5 are active): "Install the GitHub App" (`installUrl`) and "I already installed it" (`authorizeUrl`), both with `state` ([§3](#how-connecting-works)).
4. **Auto-move** switch: "Move linked tasks to Done when their pull request is merged". Calls 3.5 with `autoMove`.
5. **Branch commits** switch: "Link every commit on a task's branch, even without the key in its message". Calls 3.5 with `branchCommits`.
6. Disconnect asks "Disconnect ahmed/sprintory-web? New activity will no longer be linked; existing links stay." then calls 3.4.

### 7.2 GitHub callback page (`/integrations/github/callback`)

1. Check `state` against `sessionStorage`; on mismatch show the error of [§3](#how-connecting-works).
2. Call 3.2 with `code`. Show the repository list (`alreadyConnected` ones disabled), or the "Install the GitHub App…" message when it is empty.
3. On pick, call 3.3, then go back to the Integrations page. On `409`, show the message.

### 7.3 Task page: GitHub section

- Call 3.6. One line per link: an icon per type, the title (the PR number for PRs), the state badge for PRs, the author, the relative date, and the link to GitHub (opens in a new tab with `rel="noopener noreferrer"`).
- Show "Repository disconnected" on links with `repositoryDisconnected: true`.
- Titles are **plain text from GitHub**: render as text, never as HTML.
- Hide the section when there are no links.

### 7.4 Board card

- When `pullRequest` is not `null`, a small badge with the PR state ([§3.7](#37-the-pr-badge-taskresponsepullrequest)).

### 7.5 Calendar feeds page (user settings)

1. Call 5.1.
2. **Personal feed**: "Create link" or, if it exists, "Regenerate link" and "Delete".
3. **Project feeds**: one row per project the user can create a feed for (from the project list, with `CALENDAR_FEED` in `permissions`), with the same three actions. A project's Overview can also offer it.
4. After create or regenerate, show the URL once in a copy field with:
   - "Keep this link private. Anyone with it can see these dates."
   - "Add it in Google Calendar under Other calendars > From URL. Calendar apps refresh it on their own schedule, which can take several hours."
   - "This link is shown only once. To see it again, regenerate it (the old link stops working)."
5. Regenerate asks "The current link will stop working everywhere you added it. Continue?".

---

## 8. Audit log and notifications

| Action | Target | When | `changes` |
| --- | --- | --- | --- |
| `GITHUB_REPOSITORY_CONNECTED` | the project | 3.3 | `repository`: `null` → full name |
| `GITHUB_REPOSITORY_DISCONNECTED` | the project | 3.4 | `repository`: full name → `null` |
| `GITHUB_AUTO_MOVE_CHANGED` | the project | 3.5, only when the value changes | `autoMove`: `true` → `false` (or back) |
| `GITHUB_BRANCH_COMMITS_CHANGED` | the project | 3.5, only when the value changes | `branchCommits`: `false` → `true` (or back) |

- Creating, regenerating and deleting calendar feeds is not logged: a feed is the user's own and grants no new access.
- An auto-move sends the normal `TASK_STATUS_CHANGED`; a task left behind because it is blocked or has open subtasks sends `GITHUB_MOVE_SKIPPED` to its watchers ([§4.5](#45-auto-move-on-merge)).
- Never in a log, a notification or task history: tokens, feed URLs, the GitHub `code` or the webhook payload.

---

## 9. GitHub App setup and configuration

### 9.1 Registering the app (once per environment)

The app is registered by Ahmed on his GitHub account (Settings > Developer settings > GitHub Apps > New GitHub App):

| Field | Value |
| --- | --- |
| GitHub App name | `Sprintory` (or `Sprintory Dev` for the local one); its URL name is the `GITHUB_APP_SLUG` |
| Homepage URL | the frontend URL |
| Callback URL | `<FRONTEND_URL>/integrations/github/callback` |
| Request user authorization (OAuth) during installation | **on** |
| Expire user authorization tokens | on (the default) |
| Setup URL | empty (the callback above is used instead) |
| Webhook | active, URL `https://api.<domain>/api/v1/integrations/github/webhook` (local: the smee.io URL of §9.2), secret: a long random string |
| Repository permissions | Contents: **Read-only**; Pull requests: **Read-only**; Metadata: **Read-only** (mandatory) |
| Subscribe to events | **Create**, **Push**, **Pull request** |
| Where can this app be installed | Any account |

After saving, note the **Client ID** and generate a **client secret**. No private key is needed ([§12](#12-decisions)).

Use **two apps**: a dev app whose webhook goes to smee.io, and the production app. A GitHub App has exactly one webhook URL.

### 9.2 Testing webhooks locally

GitHub cannot reach `localhost`. Use [smee.io](https://smee.io), GitHub's recommended relay:

1. Open https://smee.io and click **Start a new channel**; use its URL as the dev app's webhook URL.
2. Run `npx smee-client --url https://smee.io/<channel> --target http://localhost:8080/api/v1/integrations/github/webhook`.
3. Deliveries, and the **Redeliver** button for testing criterion 9, are under the app's settings > Advanced > Recent Deliveries.

### 9.3 Configuration

| Property | Environment variable | Default | Meaning |
| --- | --- | --- | --- |
| `app.github.app-slug` | `GITHUB_APP_SLUG` | empty | builds `installUrl` |
| `app.github.client-id` | `GITHUB_CLIENT_ID` | empty | builds `authorizeUrl`; code exchange |
| `app.github.client-secret` | `GITHUB_CLIENT_SECRET` | empty | code exchange |
| `app.github.webhook-secret` | `GITHUB_WEBHOOK_SECRET` | empty | signature check; empty = every delivery is refused |
| `app.integrations.calendar.sprint-path` | – | `/workspaces/{workspaceId}/projects/{projectId}/sprints/{sprintId}` | feed link to a sprint |
| `app.integrations.calendar.milestone-path` | – | `/workspaces/{workspaceId}/projects/{projectId}/milestones/{milestoneId}` | feed link to a milestone |

- `configured` (3.1) is `true` only when slug, client id and client secret are all set. Without them the application still starts.
- Secrets live only in environment variables (`.env` locally, `deploy/.env` in production), never in the database or the repository.
- Task links in feeds reuse `app.notifications.task-path`.
- Feed tokens are part of the URL, so they appear in Nginx Proxy Manager's access logs. Treat those logs as confidential ([deployment.md](./deployment.md)).

---

## 10. Data model

Migration `V31__integrations.sql`:

| Table / change | Columns and rules |
| --- | --- |
| `projects.github_auto_move` | `boolean not null default true` |
| `projects.github_branch_commits` | `boolean not null default false`; added in `V35__feedback_fixes_and_project_files.sql` with the audit action |
| `github_repository_connections` | `project_id` (cascade), `github_repository_id`, `installation_id`, `full_name`, `connected_by_id` (set null), `connected_at`, `disconnected_at`, audit columns. One active connection per (project, repository): partial unique index where `disconnected_at is null` |
| `github_links` | `task_id` (cascade), `connection_id` (cascade), `type`, `external_id` (branch name, commit SHA or PR id), `title`, `author`, `url`, `pr_number`, `state`, `occurred_at`, `updated_at`. Unique (`task_id`, `type`, `external_id`) |
| `github_webhook_deliveries` | `delivery_id` (unique), `event`, `payload`, `status` (`PENDING` / `PROCESSED` / `IGNORED` / `FAILED`), `attempts`, `last_error`, `received_at`, `processed_at` |
| `calendar_feeds` | `user_id` (cascade), `project_id` (nullable = personal; cascade), `token_hash` (unique, SHA-256), audit columns. One personal feed per user and one feed per (user, project): partial unique indexes |
| `task_history.actor_id` | now nullable (GitHub moves of unassigned tasks) |
| `ck_audit_log_entries_action` | adds the three actions of [§8](#8-audit-log-and-notifications) |

- Deleting a project or workspace deletes its connections, links and feeds; deleting a user deletes their feeds.
- **Leaving:** removing someone from a project deletes their feed of that project; leaving a workspace deletes their feeds of its projects. Their personal feed stays and simply loses those tasks.
- Feed tokens: 32 random bytes, Base64URL, stored as a SHA-256 hash (as refresh and email-link tokens).

---

## 11. What the API reveals

- **To GitHub:** nothing. The platform only reads; it never writes to repositories.
- **From GitHub, to project members:** branch names, first lines of commit messages, PR titles, authors' GitHub logins and links. Only items that mention a key of the project are stored; everything else in a delivery is dropped after processing and deleted with the delivery after 30 days.
- **A calendar feed** shows task keys, titles, due dates, column names, sprint and milestone names to anyone holding its URL. It is the owner's responsibility to keep it private; regenerate if it leaks.
- Connecting needs access to the repository on GitHub ([§3](#how-connecting-works)), so a PM cannot connect someone else's repository.

---

## 12. Decisions

| Date | Decision |
| --- | --- |
| 11 Dec 2026 | **Inbox, not `@Async`.** The webhook stores the delivery id and raw payload and answers `202`; a scheduled job processes them with retries (like the email outbox). GitHub does not retry by itself, so an event that failed in an `@Async` thread would be lost, and its id would block a manual redelivery. |
| 11 Dec 2026 | **Ownership proven by GitHub user authorization.** The `installation_id` in GitHub's redirect can be forged, so the app asks GitHub which installations and repositories *this user* can access. As a result **no App private key or App JWT is needed** (the story's technical note listed them): webhooks need only the secret, and listing uses the user's short-lived token, which is never stored. Env vars are the client id and secret instead. |
| 11 Dec 2026 | **Auto-move actor:** `GitHub (PR #n) - <assignee>` with the assignee's id, or `GitHub (PR #n)` with no id. `task_history.actor_id` became nullable. |
| 11 Dec 2026 | **Open subtasks or open blockers skip the auto-move**: the confirmation a manual move needs cannot be given by a webhook. |
| 11 Dec 2026 | **Auto-move is a project setting**, not per repository (the story: "the PM can turn it off per project"). Only top-level tasks move. |
| 15 Dec 2026 | **A skipped auto-move is no longer silent** (feedback): a task left behind because it is blocked or has open subtasks sends `GITHUB_MOVE_SKIPPED` to its watchers, with the blockers' keys and the number of open subtasks (V34). Already-done tasks and auto-move turned off send nothing. **Subtasks now move too**, before the tasks of the same PR; this replaces "only top-level tasks move" above. |
| 16 Dec 2026 | **Commits can be linked by their branch** (feedback): a project setting `branchCommits`, off by default so nothing changes until a Project Manager turns it on, switched on the same endpoint as auto-move and audited the same way (V34). The push's own branch is used, not earlier `BRANCH` links, so it also works for branches created before the repository was connected. |
| 11 Dec 2026 | **One repository may be connected to several projects**; each links its own keys. Max 5 active connections per project. |
| 11 Dec 2026 | **Feeds:** one personal (any user, own assigned tasks) and one per project (new `CALENDAR_FEED`, every role but Viewer) per user. Regenerating replaces the token in place; delete removes the row. No `revoked_at` column (the story's table had one): a deleted token simply does not exist. |
| 11 Dec 2026 | **Read-only projects drop out of the personal feed too**, not only the project feed. |
| 11 Dec 2026 | Feeds are generated with **ical4j**, which handles escaping, line folding and date formats. |
| 11 Dec 2026 | **Removal deletes the person's project feeds**, so an old link never works again after rejoining. Every download also re-checks access. |
| 11 Dec 2026 | Paths follow the `/api/v1` prefix (the story wrote `/api/integrations/github/webhook` and `/ical/{token}.ics`). Table names are plural. |
| 12 Dec 2026 | PMP-63 is merged, so requests by people are refused in read-only projects by `ProjectAccess.requireActive` ("Project is read-only."), not by checks of this feature. Webhook processing and feed downloads have no such request and still check the lifecycle and the archive themselves. |

---

## 13. Implementation status

| Part | Status |
| --- | --- |
| This contract | written 11 Dec 2026 |
| V31 migration, permissions, configuration | done 11 Dec 2026 (ical4j 4.5.0, `ical4j.properties`, `permitAll` for the webhook and feed download) |
| Task key extraction, signature check | done 11 Dec 2026 (`TaskKeyExtractor`, `GitHubSignature`) |
| Webhook endpoint, inbox, processing, links, auto-move | done 11 Dec 2026 (`GitHubWebhookController`, `GitHubWebhookService`, `GitHubDeliveryWorker`, `GitHubEventProcessor`, `TaskApiService.moveToDoneByGitHub`) |
| Connect flow (authorize, connect, disconnect, auto-move switch), audit | done 11 Dec 2026 (`GitHubIntegrationService`, `GitHubClient`, `JwtService` connect token) |
| Task links endpoint, `TaskResponse.pullRequest` | done 11 Dec 2026 (`GitHubIntegrationController`, `TaskApiService.pullRequestsOf`) |
| Calendar feeds (endpoints, download, rate limit, clean-up on removal) | done 12 Dec 2026 (`CalendarFeedService`, `CalendarRenderer`, `CalendarFeedController`, shared `common/SlidingWindowRateLimiter`) |
| Tests | done 12 Dec 2026 (`TaskKeyExtractorTest`, `GitHubSignatureTest`, `GitHubWebhookServiceTest`, `GitHubEventProcessorTest`, `GitHubIntegrationServiceTest`, `CalendarFeedServiceTest`, `CalendarRendererTest`, auto-move in `TaskApiServiceTest`, matrix in `ProjectRoleTest`); `clean verify` green after merging main, 1325 tests |
| Branch commits switch (`branchCommits`) | done 16 Dec 2026 (V34, `GitHubIntegrationService.setAutoMove`, `GitHubEventProcessor.pushed`; tests in `GitHubEventProcessorTest`, `GitHubIntegrationServiceTest`) |
| Manual end-to-end run (smee.io, a real repository, Google Calendar) | not started |


## SPR-184 — Multiple assignees

The [multiple-assignees contract](./multiple-assignees-docs.md) supersedes single-assignee assumptions in the examples above. Legacy scalar fields remain read-compatible; new task clients use `assigneeIds`.
