# Sprintory — Slack integration API contract (R28)

**Status:** original message-only backend implemented against main `ff968f7`, branch `features/slack-integration`; migration assigned V34 by agreement. Full local Maven verification of the original implementation passed on 14 December 2026 (1,332 passed, 4 skipped). **Project-file synchronization extension:** Stage 1 transport and Stage 2 OAuth/switch foundation verified locally on 16 December 2026 (1,350 tests passed, 4 skipped). Stage 3 queue/worker supplied for verification; the actual project-file source and frontend integration remain pending. See [§11 Implementation status](#11-implementation-status) and [§12 Project file synchronization](#12-project-file-synchronization).
**Applies to:** `/api/v1/projects/{projectId}/integrations/slack/**`, the frontend `/integrations/slack/callback` page, Slack event delivery, project-file uploads and reconnect notifications.
**Related:** [Requirements](./requirements.md) R28, [Roles and permissions](./roles-docs.md), [API conventions](./api-conventions.md), [Authentication](./auth-endpoints.md), [Project lifecycle](./project-lifecycle-docs.md) (PMP-63), [Notifications](./notifications-docs.md), [Audit log](./audit-log-docs.md). Depends on PMP-58 / PMP-59, PMP-63 and the project-wide files implementation (R25). The file extension must use the actual project-file storage contract once merged.

This document is the shared backend/frontend reference for Slack integration. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

The story: *As a project manager, I want to connect Slack channels to my project, so that my team sees important project updates and, when enabled, new project-wide files in Slack without opening the platform.*

- **One-way integration.** Sprintory posts event messages using incoming webhooks and, when explicitly enabled, uploads new project-wide files using the Slack Web API. It reads neither Slack messages nor Slack files.
- **Up to five channels per project.** The same Slack workspace/channel may be connected to several projects. Reconnecting an existing channel refreshes it without using another place.
- **Each channel has five event switches and one independent file synchronization switch.** Changing one connection does not change the others.
- Scrum and Kanban are supported. Sprint events apply only to Scrum.
- Connections are either `CONNECTED` or `NEEDS_RECONNECTING`. Disconnecting removes the connection from the visible list and cancels pending delivery.
- A `COMPLETED` or `ARCHIVED` project is read-only. Only enabled lifecycle messages are posted in these states. An archived workspace is also read-only for integration management.
- No DMs, slash commands, task editing from Slack, chat synchronization, Slack-to-Sprintory file import, task/subtask attachment uploads to Slack, historical file backfill, edit/delete mirroring, link previews, Teams/Discord integration or Marketplace publishing.
- Everyone in the destination Slack channel can see posted updates and any uploaded file contents, even if they cannot access the project. File synchronization is off by default and requires explicit opt-in for each channel (§12). Opening a Sprintory link still requires authentication and project access.

### Who can do what

| Action | Not logged in | Cannot see project | Project member without `INTEGRATION_MANAGE` (including Viewer) | PM / workspace Admin |
| --- | --- | --- | --- | --- |
| Read Slack settings and channels | 401 | 404 | allowed | allowed |
| Start authorization / finish / cancel | 401 | 404 | 403 | allowed (writable only) |
| Change switches | 401 | 404 | 403 | allowed (writable only) |
| Disconnect | 401 | 404 | 403 | allowed (writable only) |
| Send a test message | 401 | 404 | 403 | allowed (writable only) |

Use the returned `canManage` flag for management controls. It combines the existing `INTEGRATION_MANAGE` permission with project and workspace writability. Workspace admins can manage a visible project even without a project membership. The backend checks every operation again. A visible but read-only project or workspace permits GET; mutation returns the existing 409 lifecycle/workspace error for an otherwise authorized caller.

---

## 2. Endpoints at a glance

All paths below start with `/api/v1`. Bodies are JSON in `camelCase`. Use the existing authenticated API client (`credentials: 'include'` / Axios `withCredentials: true`). Every endpoint requires the access-token cookie.

| # | Method | Path | Request | Success |
| --- | --- | --- | --- | --- |
| 3.1 | GET | `/projects/{projectId}/integrations/slack` | none | `200` + `Settings` |
| 3.2 | POST | `/projects/{projectId}/integrations/slack/authorize` | none | `200` + `Authorization` |
| 3.3 | POST | `/projects/{projectId}/integrations/slack/callback` | `Callback` | `200` + `Channel` |
| 3.4 | POST | `/projects/{projectId}/integrations/slack/cancel` | `Cancel` | `204` |
| 3.5 | PATCH | `/projects/{projectId}/integrations/slack/channels/{connectionId}` | `SwitchRequest` | `200` + `Channel` |
| 3.6 | DELETE | `/projects/{projectId}/integrations/slack/channels/{connectionId}` | none | `204` |
| 3.7 | POST | `/projects/{projectId}/integrations/slack/channels/{connectionId}/test` | none | `204` |

### Path variables

| Variable | Where it comes from |
| --- | --- |
| `{projectId}` | Numeric project ID from the existing project response |
| `{connectionId}` | Numeric `Channel.id`, not Slack's `channelId` |

There is no pagination (maximum five live connections). There is no separate API for entering a webhook URL or Slack token manually.

### Bodies

```jsonc
// Authorization
{ "authorizeUrl": "https://slack.com/oauth/v2/authorize?...", "state": "<server-generated-state>" }

// Callback
{ "code": "<code from Slack>", "state": "<state from Slack>" }

// Cancel
{ "state": "<state from Slack>" }

// SwitchRequest (five original fields required; fileSync optional for older clients)
{
  "sprintEvents": true,
  "taskDone": true,
  "projectLifecycle": true,
  "taskCreatedAssigned": false,
  "includeSubtasks": false,
  "fileSync": false
}

// Settings
{
  "configured": true,
  "canManage": true,
  "channels": [
    {
      "id": 12,
      "teamId": "T123",
      "teamName": "Example workspace",
      "channelId": "C123",
      "channelName": "#updates",
      "connectedById": 7,
      "connectedByName": "Sara Example",
      "connectedAt": "2026-12-14T12:00:00Z",
      "configurationUrl": "https://example.slack.com/services/B123",
      "status": "CONNECTED",
      "sprintEvents": true,
      "taskDone": true,
      "projectLifecycle": true,
      "taskCreatedAssigned": false,
      "includeSubtasks": false,
      "fileSync": false,
      "fileSyncStatus": "READY"
    }
  ]
}
```

A single object from `channels` is also the `Channel` response returned by callback and PATCH.

| Field | Rules |
| --- | --- |
| `configured` | Slack credentials, encryption key and HTTPS redirect configuration are valid. This is not a live connectivity check. |
| `canManage` | Caller has integration management permission and the project/workspace is writable. Independent of `configured`. |
| `channels` | Live connections ordered by numeric ID. Empty array `[]` if none; disconnected rows are excluded. |
| `teamId`, `channelId` | Slack identifiers; together identify the destination. Do not use as the numeric connection ID. |
| `teamName`, `channelName` | Display strings from Slack. Render as plain text. |
| `connectedById`, `connectedByName` | Last user who connected/refreshed the channel. ID can be null after user deletion; name is a stored snapshot. |
| `connectedAt` | UTC ISO 8601 timestamp of connection or last refresh. |
| `configurationUrl` | Optional Slack configuration link; can be null. It is not the incoming webhook URL. |
| `status` | `CONNECTED` or `NEEDS_RECONNECTING`. Both count toward the five-channel limit. |
| `code` | Required non-blank string, maximum 2,048 characters. |
| `state` | Required non-blank string, maximum 128 characters. Server-issued, single-use, valid for ten minutes. |
| Five original switches | Required non-null booleans in PATCH. Send the entire current set with the changed value. |
| `fileSync` | Boolean; false by default. New clients send it with the other switches. Omission in PATCH preserves the stored value; explicit null is invalid. |
| `fileSyncStatus` | Read-only: `READY`, `REAUTH_REQUIRED`, or `CHANNEL_ACCESS_REQUIRED`. Indicates file-delivery capability, not a live health check. Independent of the message connection status. See §12. |

---

## 3. Endpoints in detail

### 3.1 Read Slack settings

`GET /api/v1/projects/{projectId}/integrations/slack`

- **Who:** anyone who can see the project, including Viewers and workspace admins. Read-only projects/workspaces can read.
- **Response `200`:** `Settings` as in §2. Use `configured` for OAuth/test availability, `canManage` for edit controls and `status` for each connection's badge.
- When Slack is not configured, existing channels remain visible and an authorized caller may still edit switches or disconnect. Authorization, callback exchange and test delivery require Slack configuration.

### 3.2 Start authorization

`POST /api/v1/projects/{projectId}/integrations/slack/authorize`

- **Who:** `INTEGRATION_MANAGE`, active project and workspace.
- **Request:** no body.
- **Response `200`:** `Authorization` as in §2. Save the returned state and redirect to `authorizeUrl` (see §7.2).
- The backend creates a random state, stores its hash bound to the authenticated user and project, and sets a ten-minute expiry.
- Available even when five channels are already connected, because choosing an existing channel must remain possible.
- Without valid configuration: `503 SERVICE_UNAVAILABLE`.

### 3.3 Complete authorization (connect or refresh)

`POST /api/v1/projects/{projectId}/integrations/slack/callback`

```json
{ "code": "<code from Slack>", "state": "<state from Slack>" }
```

- **Who:** the same authorized user who started the flow, for the same project.
- State is consumed atomically before exchanging the code with Slack. The backend checks permissions and writability again before saving the connection. A failed callback requires a new authorization attempt.
- **Response `200`:** a `Channel` (same shape for a new connection and a refresh). A new connection gets the default switches in §4.
- Choosing the same Slack team/channel in the same project preserves `id` and all six switches, updates metadata and credentials, sets `status: "CONNECTED"`, and updates the connected-by information and timestamp.
- A sixth distinct live connection gives `409 SLACK_CHANNEL_LIMIT_REACHED`. Invalid, expired, wrong-user, wrong-project or replayed state gives `400 INVALID_TOKEN`. A refused Slack authorization or invalid installation response gives `400 SLACK_AUTHORIZATION_FAILED`.
- Reload settings after success. Never send or store a Slack access token or incoming webhook URL in the frontend.

### 3.4 Cancel authorization

`POST /api/v1/projects/{projectId}/integrations/slack/cancel`

```json
{ "state": "<state from Slack>" }
```

Consumes a valid pending state for the current authorized user/project without exchanging a code or creating a connection. Returns `204` with no body. Invalid/expired/replayed state gives `400 INVALID_TOKEN`. On cancellation, clear the local attempt and return to Integrations even if the state has already expired.

### 3.5 Change channel switches

`PATCH /api/v1/projects/{projectId}/integrations/slack/channels/12`

```json
{
  "sprintEvents": true,
  "taskDone": true,
  "projectLifecycle": true,
  "taskCreatedAssigned": true,
  "includeSubtasks": false,
  "fileSync": false
}
```

- **Who:** `INTEGRATION_MANAGE`, writable project/workspace.
- Send the five original booleans and `fileSync` in the updated frontend. Missing/null original fields and an explicitly null `fileSync` are validation errors; omitted `fileSync` is unchanged for compatibility. Enabling file synchronization requires `fileSyncStatus: READY`, a connected channel, valid Slack configuration and the explicit warning in §12. Otherwise reject the enable request without changing any switches.
- **Response `200`:** updated `Channel`. Use the returned values as the new UI state.
- Unchanged values produce no switch-change audit entry. Turning a switch off cancels matching pending messages; turning it on does not replay old events. Other channels are unaffected.
- Broken connections can have their switches edited, but will not send messages until refreshed. The connection must belong to this project and must not be disconnected; otherwise 404.

### 3.6 Disconnect a channel

`DELETE /api/v1/projects/{projectId}/integrations/slack/channels/12`

- **Who:** `INTEGRATION_MANAGE`, writable project/workspace.
- **Response `204`:** no body. Remove the channel from the list or reload settings.
- Erases this connection's encrypted webhook and bot-token copies and cancels queued/claimed message and file work. Previously delivered Slack messages and uploaded file copies remain. A repeat delete or foreign/missing connection returns 404.
- Does not revoke the Slack token or remove the app from Slack, because other connections may use the same Slack workspace. If available, show `configurationUrl` so the PM can manage the Slack-side installation.
- An HTTP request already sent to Slack cannot be recalled (§10).

### 3.7 Send a test message

`POST /api/v1/projects/{projectId}/integrations/slack/channels/12/test`

- **Who:** `INTEGRATION_MANAGE`, writable project/workspace. Slack must be configured and the channel must be connected.
- No request body. This is a synchronous, bounded HTTP check, not an outbox message. It does not depend on the event switches and is not retried automatically.
- **Response `204`:** Slack accepted the test. Show success only after this response.
- A broken channel gives `409 SLACK_NEEDS_RECONNECTING`; a busy/rate-limited channel gives `429 SLACK_RATE_LIMIT`; upstream or delivery errors give 502. A test can itself discover a broken connection. Reload settings on failure and show the backend message.

---

## 4. Events and message rules

| Field | UI label | Default | Events |
| --- | --- | --- | --- |
| `sprintEvents` | Sprint events | On | Started, completed, cancelled, overdue (once daily, UTC; Scrum only) |
| `taskDone` | Task done | On | Transition from a non-DONE column category into DONE, including GitHub PR auto-move |
| `projectLifecycle` | Project lifecycle | On | Completed, archived, restored, reopened |
| `taskCreatedAssigned` | Task created and assigned | Off | Task creation and later addition of one or more assignees |
| `includeSubtasks` | Include subtasks | Off | Extends both task switches to subtasks |
| `fileSync` | File synchronization | Off | Newly uploaded project-wide files only; separate delivery flow in §12 |

- A task created with one or more assignees generates one creation/assignment message, not two. Adding several assignees in a single edit generates at most one assignment message; removing assignees alone does not trigger an assignment message. SPR-184 compatibility must be verified on the merged task model. Initial assignment is distinguished from later assignment in the event.
- DONE → DONE does not send a message, even if the column changes. Renaming a column does not define whether it is DONE; category does.
- The actor's own actions are posted too. Automated overdue events do not need a human actor.
- Only enabled lifecycle events may be sent when the project is COMPLETED or ARCHIVED. Pending ordinary messages are cancelled at completion/archive and are not replayed after reopen/restore.
- Switches are evaluated at enqueue and before delivery. Disabled events do not accumulate for later replay.
- Task messages contain only the project name, task key/title, event, actor name and a link. Example: `[Mobile App] MOB-42 Login page was moved to Done by Sara`. The assignment event describes the assignment without exposing email addresses.
- Sprint and lifecycle messages contain the relevant project/event details and a project link. Descriptions, comments, task attachments, archive/cancel reasons and email addresses are not included in event messages. Project-wide file uploads are a separate, opted-in exception (§12); file bytes are deliberately shared as Slack files, not embedded in these messages.
- User-supplied names and titles are rendered as plain text; Slack mentions such as `<!channel>` are not expanded. Email-like text and Slack webhook URLs are redacted; link unfurls are disabled. The separate link is built from the configured Sprintory frontend URL, not user-entered text.

---

## 5. Errors

All errors use the existing Sprintory envelope ([API conventions](./api-conventions.md#4-standard-error-responses)).

```json
{
  "timestamp": "2026-12-14T12:00:00Z",
  "status": 409,
  "code": "SLACK_CHANNEL_LIMIT_REACHED",
  "message": "A project can have at most 5 Slack channels.",
  "path": "/api/v1/projects/12/integrations/slack/callback"
}
```

**Branch on `code`, not on `message`.** Messages are safe to display. Validation errors may include `fieldErrors`.

| Status | Code | When |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Required fields missing/blank/null or DTO size constraint violated |
| 400 | `BAD_REQUEST` | Malformed JSON or invalid path parameter |
| 400 | `INVALID_TOKEN` | Authorization state invalid, expired, consumed, or bound to another user/project |
| 400 | `SLACK_AUTHORIZATION_FAILED` | Slack refused code exchange or returned an invalid installation |
| 401 | `AUTHENTICATION_ERROR` | Authentication required |
| 403 | `ACCESS_DENIED` | Visible project but caller lacks `INTEGRATION_MANAGE` |
| 404 | `RESOURCE_NOT_FOUND` | Invisible/missing project, missing/foreign/disconnected channel |
| 409 | `WORKSPACE_ARCHIVED` | Archived workspace mutation |
| 409 | `CONFLICT` | Completed/archived project mutation |
| 409 | `SLACK_CHANNEL_LIMIT_REACHED` | Sixth distinct live channel |
| 409 | `SLACK_NEEDS_RECONNECTING` | Test on a broken channel, a test that detects a broken connection, or an attempt to enable file sync on a broken channel |
| 409 | `SLACK_FILE_SYNC_UNAVAILABLE` | Enable file sync without usable file credentials or while channel access needs repair |
| 429 | `SLACK_RATE_LIMIT` | Test cannot reserve channel delivery or Slack rate-limits the test |
| 502 | `SLACK_UNAVAILABLE` | Slack OAuth endpoint or message transport temporarily unavailable |
| 502 | `SLACK_DELIVERY_FAILED` | Test message rejected or cancelled before delivery |
| 503 | `SERVICE_UNAVAILABLE` | Slack configuration unavailable |

Ordinary task/sprint/lifecycle/project-file APIs do not return Slack transport errors. For failed authorization exchange, restart the flow instead of resubmitting the consumed state. For test failure, refresh connection status. For failed switch changes, keep the last confirmed state and allow retry.

---

## 6. Notifications and audit log

A permanently broken connection transitions to `NEEDS_RECONNECTING`, cancels its pending messages and notifies the current project managers once for that broken episode. Notification type: `SLACK_NEEDS_RECONNECTING`. The notification is about the project, not a particular task. Bell notifications use existing infrastructure; email is queued according to the recipient's `PROJECT_MEMBERSHIP` email preference. Reconnecting clears the episode so a later independent failure may notify again.

The following audit actions use the existing project audit context:

| Action | When |
| --- | --- |
| `SLACK_CHANNEL_CONNECTED` | New connection or refresh |
| `SLACK_CHANNEL_DISCONNECTED` | Local disconnection |
| `SLACK_SWITCHES_CHANGED` | Actual changes to the six switches |

Audit data contains channel identifiers and relevant switch changes, never the webhook URL, OAuth code, Slack access token, upload URL, file bytes or encryption key. File-sync health failures use a distinct PM notification episode as specified in §12.

---

## 7. Frontend flows

### 7.1 Project settings > Integrations > Slack

- Load GET settings when opening the section and after connect, disconnect or failed test. Display workspace name, channel name, connected-by name, timestamp, status, the six switches and file-sync capability on each connection. Render `NEEDS_RECONNECTING` as “Needs reconnecting”.
- Show a read-only list if `canManage` is false. Use `configured` to disable authorization and test when unavailable, but keep authorized edit/disconnect controls for existing connections.
- For Kanban, hide or disable the Sprint events control; retain its value in the full PATCH request. No sprint events are emitted for Kanban.
- Show connected count out of five. Do not disable authorization solely because five channels exist; refresh of an existing channel remains allowed.
- Show this warning before redirecting to Slack:

  > Everyone in this Slack channel will see these updates, even if they are not members of this project.

### 7.2 Add to Slack and callback

1. Call POST authorize. In `sessionStorage`, save the returned state, numeric project ID and a local return route to the project's Integrations page. Redirect the browser to `authorizeUrl`. Do not replace the state with a client-generated value.
2. Slack redirects the browser to `{FRONTEND_URL}/integrations/slack/callback` (HTTPS), with `code` and `state`, or `error` and `state` on cancellation/failure.
3. Compare the returned state with the locally stored attempt. Missing/mismatched state: refuse the callback locally, clear callback parameters and show an error. The backend also independently verifies state.
4. If Slack returned an error (including `access_denied`), call POST cancel with the matching state. Clear the attempt and return to Integrations with a cancellation/error message. Do not call the code-exchange endpoint in this case.
5. Otherwise send POST callback with the code and state under the same authenticated user. Handle the `200 Channel` response, clear the attempt and callback query parameters, return to Integrations and reload GET settings.
6. On callback failure, show the error and allow a fresh Add to Slack attempt. Never automatically resubmit a consumed callback on a component remount. Do not log codes or states or persist them outside the short-lived session attempt. Use a local validated return route, not an arbitrary external redirect.

The callback page is frontend-owned. OAuth code exchange and webhook/bot-token validation and storage are backend-owned.

### 7.3 Reconnect, switches, test and disconnect

- Needs reconnecting: show a Reconnect action that uses the same authorize/callback flow. Explain that the PM should choose the same Slack workspace/channel to preserve switches.
- Switches: send the complete six-boolean request, prevent overlapping saves for one channel and use the returned `Channel` to refresh it.
- Test: disable repeated clicks while the request is in flight; show success on 204 only. On failure show the API message and reload settings. Do not run automatic retries from the UI.
- Disconnect: confirm that future messages and file uploads stop but previously delivered copies stay in Slack. On success remove the channel. If `configurationUrl` is available, expose it as an external Slack management link (`noopener noreferrer`); do not label it as a webhook.

---

## 8. Data model and delivery

Migration `V34__slack_integration.sql` adds the Slack connection, OAuth state, outbox and shared channel-rate tables and extends the audit/notification constraints. No new Sprintory role permission is introduced. The project-file extension adds the schema changes in §12; Stage 2 uses provisional `V35__slack_file_credentials.sql` and Stage 3 uses provisional `V36__slack_file_outbox.sql` for local verification only. Coordinate their final Flyway versions with project-wide files before merge/deployment. If V34 is still unapplied and the original Slack PR is unmerged, fold the extension into V34 only after verifying that no persistent environment has executed it. Otherwise use the next agreed unused version.

| Table | Purpose |
| --- | --- |
| `slack_connection` | Project and Slack destination, display metadata, encrypted webhook, switches, connection status and generation |
| `slack_oauth_state` | Hashed single-use authorization state, user/project binding and expiry |
| `slack_outbox` | Rendered message payload, connection generation, event kind, attempts, next attempt, status and delivery claim |
| `slack_channel_rate` | Shared per-workspace/channel delivery reservation and provider rate-limit pause |

The separate `SlackEventListener` writes outbox messages synchronously inside the originating action transaction; rollback also rolls back the queued messages. No Slack HTTP call is made inside that action. The existing task assignment/status events are extended, and `ProjectLifecycleChanged` is added. A scheduled `SlackWorker` delivers from a dedicated executor. Database claims use a 60-second lease; HTTP runs outside those transactions. The worker polls every second and handles up to 20 deliveries per pass. Completed, failed and cancelled jobs are retained for 30 days.

| Failed attempt | Normal delay before retry |
| --- | --- |
| 1 | 1 minute |
| 2 | 5 minutes |
| 3 | 15 minutes |
| 4 | 1 hour |
| 5 | 6 hours |
| 6 | Give up |

- Timeouts and server errors retry. HTTP 429 respects `Retry-After` (at least the normal retry delay), sharing the pause across projects using the same Slack workspace/channel. The parsed provider delay is bounded to one year. Normal delivery and test requests share a roughly one-message-per-second channel rate reservation.
- Permanent broken responses (`no_service`, `no_service_id`, `no_active_hooks`, `invalid_token`, `channel_not_found`, `channel_is_archived`, `action_prohibited`, `posting_to_general_channel_denied`, `team_disabled`, `invalid_auth`, `token_revoked`, `account_inactive`, HTTP 404/410, or unreadable/invalid stored webhook) stop delivery for the affected connection. Other permanent message errors are not retried.
- Healthy refresh preserves pending messages, invalidating work claimed with old credentials. Broken connections resume sending new events after reconnection; old cancelled messages are not replayed.

---

## 9. Configuration and privacy

Register one Slack app with bot scopes `incoming-webhook` and `files:write`, enable distribution, and configure the exact HTTPS redirect `{FRONTEND_URL}/integrations/slack/callback` in OAuth & Permissions. No Marketplace publication is required. Real OAuth testing uses the deployed HTTPS frontend or an HTTPS tunnel; ordinary HTTP localhost is not supported by this implementation.

| Environment variable | Purpose |
| --- | --- |
| `SLACK_CLIENT_ID` | Slack app client ID |
| `SLACK_CLIENT_SECRET` | Slack app OAuth client secret |
| `SLACK_ENCRYPTION_KEY` | Base64-encoded 32-byte encryption key |

Generate the encryption key once with `openssl rand -base64 32`. Keep it stable across instances and deployments. Rotation requires explicit re-encryption or reconnecting existing channels. Without valid configuration, the application starts and GET settings returns `configured: false`. `app.slack.worker-enabled=false` can disable the scheduled delivery/cleanup worker in tests.

The backend encrypts incoming webhook URLs using AES-256-GCM, with a fresh nonce and authenticated connection identity. Only exact HTTPS `hooks.slack.com` service URLs are accepted; HTTP redirects are disabled. Slack configuration URLs are separately validated and may be null. The OAuth bot access token is encrypted using AES-256-GCM with a separate nonce and credential-purpose binding, and retained only server-side for file delivery. Existing webhook-only connections remain valid for messages and must reconnect before enabling files. Do not request user tokens, read scopes or additional message-writing scopes for this extension. OAuth state is stored as a hash and expired state is cleaned up periodically.

No incoming webhook URL, Slack token, encryption key or raw provider error body belongs in an API response, audit entry or log. Do not enable HTTP wire logging or SQL bind parameter logging in production. The webhook secret is not returned even to the PM or workspace admin. Ordinary connection display metadata and the validated configuration link are visible to eligible readers.

---

## 10. Known limitations

- Disconnecting, changing switches and project closure cancel pending work, and delivery rechecks eligibility immediately before HTTP. An HTTP request already in flight cannot be recalled; a narrow claim-to-send race remains. Messages already delivered to Slack stay there.
- Incoming webhooks do not offer an idempotency key. A lost success response or worker crash after Slack accepts the message can produce duplicates on retry. The outbox provides bounded at-least-once attempts, not an exactly-once delivery guarantee.
- Slack availability and its delivery limits are external. Giving up after the final attempt does not roll back the project action.
- Live Slack OAuth and message delivery remain pending integrated acceptance testing (see §11). Automated backend verification passed; this does not establish that every end-to-end acceptance criterion has passed.

---

## 11. Implementation status

Original backend base `ff968f7`; original migration now assigned V34. The results below are historical message-only verification, not verification of the file extension or of the merged SPR-179/184 changes. File-sync backend/frontend implementation and integrated acceptance remain pending.

| Area | Status |
| --- | --- |
| Channel management, OAuth, encryption, permissions and audit | Implemented |
| Event selection, transactional enqueue, delivery, retries and broken-channel notifications | Implemented |
| Java 17 syntax parsing | 29 changed Java files passed |
| Standalone encryption/message-formatting assertions | 17 passed |
| Targeted Maven suite | 162 passed, zero failures, errors or skips |
| Full Maven clean verify (including PostgreSQL-backed integration tests) | BUILD SUCCESS; 1,332 passed, 4 skipped, zero failures or errors |
| Spring Boot JAR packaging | Passed |
| Real Slack OAuth and delivery | Pending integrated testing |
| Project-file synchronization backend and frontend | Stage 1 and 2 verified locally; Stage 3 queue, delivery worker and failure handling supplied for verification. Actual project-file hook/storage adapter and frontend integration pending. Do not deploy the partial extension. |
| Multi-assignee event compatibility, Swagger coverage, combined migration verification | Verified on merged baseline in Stage 2 (1,350 passed, 4 skipped) |

Run on the complete backend checkout:

```bash
bash ./mvnw -Dtest='Slack*Test,TaskApiServiceTest,SubtaskServiceTest,TaskStatusHistoryServiceTest,NotificationListenerTest,NotificationEmailsTest,AuditLogServiceTest' test
bash ./mvnw clean verify
```

Both commands passed on the complete local checkout on 14 December 2026. Re-run them in CI before merging; real Slack authorization and delivery still require integrated testing.

Acceptance checks: OAuth connect/cancel/expired or replayed state; role and lifecycle access; five-channel limit and refresh; independent switches and subtask filtering; task creation deduplication and DONE transitions (including GitHub); daily overdue and lifecycle events; plain-text rendering and absence of secrets; transaction rollback; transient failures and rate limits; disconnect with queued work; broken channel notification and reconnect. Include two channels in one project and one destination shared across two projects. Use a stub transport in automated tests, real Slack only for integrated acceptance checks.


---

## 12. Project file synchronization

### 12.1 Scope and business rules

The extension lets a PM or workspace Admin automatically copy new project-wide files into selected connected Slack channels. This is **one-way publication**, not a shared filesystem or two-way synchronization.

- The source is the committed project-wide file record under R25, not a task/subtask attachment, chat attachment, handover export or arbitrary URL. Use the project-files implementation's existing eligibility, type/size validation and storage abstraction; do not introduce a second file store or upload endpoint.
- Only new successful uploads after the switch is enabled qualify. One file per destination connection per upload record. Multi-file uploads enqueue one job per committed file per eligible channel. Identical names or bytes uploaded as distinct file records are distinct uploads. No historical backfill, renames, replacements of existing records, deletion mirroring or Slack-to-Sprintory operations.
- All six switches are independent except `includeSubtasks`, which still affects only the two task switches. A file upload does not generate an additional webhook message. The Slack file share itself is the update.
- `fileSync` defaults to false for new and migrated connections. A PM / workspace Admin with `INTEGRATION_MANAGE` explicitly enables it per channel; no new permission is required. Existing project-file upload permissions are unchanged. Uploaders should see a non-blocking notice in the project Files area when automatic sharing is enabled, including destination names; this does not grant integration management access or change file-upload authorization.
- Before enabling, show a confirmation: **New project files, including their contents, will be copied to this Slack channel. Everyone who can access the channel may see or download them, even without Sprintory access. Turning this off or deleting a file in Sprintory does not remove copies already shared in Slack.** Cancel leaves the switch unchanged. The explicit enable PATCH is the management action recorded in the audit log.
- Recheck the project/workspace lifecycle, live connection, generation, file switch, capability and source-file availability at dispatch and immediately before sharing. Disable, disconnect, soft deletion of the source file, project completion/archive or workspace archive stops unsent eligible uploads; no replay on reopen, restore, enable or reconnect. An already initiated share cannot be recalled. Previously shared files remain governed by Slack's retention and access rules.
- Share the stored file bytes and sanitized display filename only, plus minimal project/actor context if rendered as plain text. Never include storage keys, presigned URLs, file descriptions, comments, email addresses, hidden metadata fields or internal paths in the share message. Original file contents (including any embedded metadata or personal information) are not redacted by Sprintory; the warning must make this distinction clear. Use the same filename/size policy as the source, with safe display handling for control characters and Slack mentions. No public download link is created in Sprintory.

### 12.2 Authorization and UI contract

Use existing endpoints and DTOs (§2–3); no new user-facing file upload API is required. OAuth continues to use the selected incoming-webhook channel, adding bot scope `files:write`. Validate the returned team and channel and scope/token type before storing credentials. Do not accept tokens or destination IDs supplied by the browser. Reauthorization of an existing connection preserves its switches; a legacy connection without file credentials cannot enable files until reauthorized. Slack app membership in the selected channel is required for actual file delivery; if necessary, the PM must invite the app to the channel in Slack. Do not request channel-read or join scopes to automate this.

| `fileSyncStatus` | Meaning / UI |
| --- | --- |
| `READY` | Usable stored file credentials and no known file-specific failure; membership and provider availability are not guaranteed. |
| `REAUTH_REQUIRED` | Missing file scope/token or invalid/revoked file credentials. Show Reconnect to enable file sync. |
| `CHANNEL_ACCESS_REQUIRED` | Slack refused file sharing because of channel access or channel-level file restrictions. Show instructions to resolve in Slack, then reconnect to the same destination. |

`status` remains the message/general connection state; file-specific failures do not unnecessarily break working incoming webhooks. File delivery requires `status=CONNECTED`, `fileSync=true`, and `fileSyncStatus=READY`. On a file-specific permanent connection failure, suspend file delivery, cancel pending file jobs and notify the PMs once per failure episode using new type `SLACK_FILE_SYNC_NEEDS_ATTENTION`. Preserve the switch preference; after explicit repair/reconnect, only future uploads are eligible. A webhook failure that marks the entire connection broken stops both kinds of delivery. Reconnect does not revoke workspace-wide tokens or replay cancelled uploads. The existing test endpoint remains a message test, not a guarantee of file-upload access; label it accordingly.

### 12.3 Storage, delivery and retry contract

Extend `slack_connection` with encrypted bot-token credentials, the `file_sync` switch (NOT NULL, default false), and a file capability/failure status. Prefer a separate `slack_file_outbox` from the existing message outbox: store connection ID and generation, stable source project-file ID, state, attempt/lease timestamps, safe failure code and the Slack file ID when allocated. Enforce uniqueness on `(connection_id, source_file_id)` for the eligible upload event. Do not store file bytes, presigned upload URLs or credentials in jobs. A logical foreign key must follow the actual project-file deletion/retention model; never create a cascade that silently removes a still-needed claim or audit trail. Use a distinct queue or bounded worker budget so large file transfers cannot starve messages. Stage 3 uses `PENDING`, `UPLOADING`, `COMPLETING`, `SENT`, `FAILED`, `CANCELLED` and `UNCERTAIN`, with a separate workspace-scoped file-rate lease, five-minute renewable claim leases, six attempts and 30-day terminal retention. A file-specific rate limit pauses file delivery in that Slack workspace, not webhook notifications. Connection generation changes, switch disablement and closure cancel pending work in their database transaction; an already-started final share is marked uncertain if cancellation races it.

The project-file upload service publishes a newly stored project-file event and writes eligible file jobs **inside the same database transaction as the source record**, after storage has succeeded. If the transaction rolls back, no job remains. No Slack call occurs in the upload request. Storage failure prevents enqueue. The worker retrieves validated bytes through the existing local/S3 storage abstraction using server-side identity and project-bound file lookup. Stream or bounded-spool the bytes; never trust a user-provided path, buffer unbounded content, or expose a storage URL. Reuse existing lease/retry/retention conventions in §8, with operation-specific bounded timeouts and lease renewal/fencing suitable for file size. Stage 3 exposes internal `SlackFileQueue.enqueue(projectId, fileId)` and `sourceDeleted(projectId, fileId)` methods (mandatory source transaction) and a `SlackProjectFileSource` interface. No source adapter is registered until the actual project-wide file storage implementation is available; the file worker does not consume jobs without it. The current 100 MiB private spool cap is provisional; align it with the real file limit and establish crash-spool cleanup and bounded storage reads before activation. Concurrent workers must not share a claim. Never retry after cancellation or source removal.

Slack delivery uses the supported external-upload protocol:

1. Call `files.getUploadURLExternal` with the sanitized filename and exact stored byte length using the bot bearer token against `https://slack.com/api/`. Persist the returned file ID before proceeding. Do not log the upload URL or persist it as plaintext. Validate provider-returned HTTPS upload URLs against Slack's expected upload host (no arbitrary hosts, userinfo, nonstandard ports or redirects). Do not forward the OAuth bearer token to the upload URL.
2. Transfer the exact stored bytes to the validated upload URL and require successful HTTP status. Treat the URL as a short-lived secret. Incomplete unshared attempts may be abandoned and restarted within the bounded retry budget; they are not completed into a channel.
3. Recheck eligibility, then call `files.completeUploadExternal` with the returned file ID and exactly the connection's `channel_id`; never omit it or share to other destinations. Persist a completion-in-flight marker before invoking completion. Verify both HTTP success and Slack's JSON `ok: true`; save the confirmed file ID and mark delivered. Do not send a second webhook notification for the file.

For transient failures before the final share, use §8 retry delays and honor `Retry-After` on 429. Honor Slack's method/workspace rate limits as well as bounded per-channel delivery; file transfers must not block the notification worker. Inspect Slack JSON error codes even on HTTP 200. Explicitly rejected completion may retry only when the provider response establishes that the operation was not accepted and the file ID remains usable; otherwise abandon the unshared upload and retry from step 1 if known safe. A final-share timeout, ambiguous success, or crash after recording the in-flight marker must be recorded as an `UNCERTAIN` terminal result, not automatically retried with a new Slack file ID: the completion method is single-use and there is no exactly-once guarantee. Expose only sanitized operational status to administrators/logs. No read scopes are added for reconciliation.

Invalid/revoked token or missing scope suspends file delivery (`REAUTH_REQUIRED`); channel membership or destination-specific file-sharing refusal suspends it (`CHANNEL_ACCESS_REQUIRED`). A file-specific rejection such as a size/type or storage policy limit fails just that job; it must not break other channel deliveries. Bounded transient failures eventually give up. Do not alter the successful Sprintory upload response. Record sanitized job outcomes and counts; do not emit raw Slack bodies, file names, bearer headers, URLs or bytes in logs. Clean terminal metadata with the existing retention policy; do not delete files from Slack on cleanup.

### 12.4 Security and deployment

- Configure the existing app's two bot scopes: `incoming-webhook` and `files:write`. Existing connections need a new OAuth installation/authorization to obtain file credentials. OAuth redirect and environment variables remain unchanged. Do not enable Slack Events API, read scopes, user tokens, automatic channel joining, token revocation or Slack file deletion. This contract assumes non-rotating Slack bot tokens; token rotation would require a separately implemented refresh lifecycle.
- Keep secrets encrypted with the existing stable encryption key; restrict bearer use to fixed Slack Web API endpoints. Keep the file upload URL ephemeral and redact both kinds of credentials from responses, logs, SQL parameters, audit and exceptions. Do not follow redirects. The selected project and channel identities must match the stored connection and source record at every stage. No cross-project copying by guessed file IDs.
- Existing test fixtures must cover missing credentials and old message-only installations; the application starts without Slack configured. Add Swagger annotations to any changed API DTO/controller as required by current OpenAPI conventions. Use the actual merged project-wide files implementation and latest migration numbering before implementing; this contract does not assert its class, table or endpoint names.

### 12.5 Acceptance criteria for the extension

| ID | Scenario / expected result |
| --- | --- |
| F01 | New and migrated channels have file synchronization off; normal Slack events remain unchanged. |
| F02 | Only an authorized manager can enable/disable a channel's switch on a writable project/workspace, and the UI presents the confidentiality warning. Cancelling does not enable it. |
| F03 | A new committed project-wide upload is copied as a real Slack file to each enabled, healthy channel only. Batch upload creates one job per file per destination; disabled channels receive nothing. |
| F04 | Existing files, task/subtask attachments, edits, deletions and files posted in Slack are not imported or backfilled. |
| F05 | File bytes, size and safe name match the stored file. Slack receives only the selected channel's upload; no private storage URL or secret appears in responses, logs or audit. |
| F06 | Storage/transaction failure creates no Slack delivery. Slack downtime, rate limits and slow file transfer do not block a successful project upload or normal message delivery. |
| F07 | Concurrent workers do not claim the same job; bounded retries respect provider throttling; ambiguous completion does not create a second share automatically. |
| F08 | Disabling, disconnecting, source deletion or project/workspace closure cancels unsent jobs, with eligibility rechecked immediately before share; previously shared copies remain. |
| F09 | Legacy credentials require reconnect for file sync while message delivery still works. Missing scope/token or membership failures surface the file-specific status and notify PMs once; a successful repair enables only future uploads. |
| F10 | Cross-project source/connection IDs, forged OAuth state, unsafe upload URLs and unauthorized enable requests are refused. Ordinary webhook permission, limit and lifecycle tests still pass. |
| F11 | Test message remains usable independently of file switch. Existing assignment and DONE notifications remain deduplicated with SPR-184 and GitHub changes. |
| F12 | Live HTTPS OAuth and a real file share to a test Slack channel succeed; verify channel membership, disabling/reconnecting and private-channel access. No claim of live acceptance until run. |

Use mocked Slack transports and the actual project-file service/storage for automated coverage, with PostgreSQL migration/rollback and concurrency integration tests. Run full Maven verification, frontend tests/build and integrated browser acceptance after combining changes.

### Slack API references

- [Working with files](https://docs.slack.dev/messaging/working-with-files/)
- [files.getUploadURLExternal](https://docs.slack.dev/reference/methods/files.getUploadURLExternal/)
- [files.completeUploadExternal](https://docs.slack.dev/reference/methods/files.completeUploadExternal/)
- [OAuth installation](https://docs.slack.dev/authentication/installing-with-oauth/)
