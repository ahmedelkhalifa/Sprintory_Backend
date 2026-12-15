# Sprintory — Slack integration API contract (R28)

**Status:** backend implementation prepared against main `ff968f7`, branch `features/slack-integration`. Migration V34. Full Maven/PostgreSQL verification and live Slack OAuth acceptance testing are required before merge. See [§11 Implementation status](#11-implementation-status).
**Applies to:** `/api/v1/projects/{projectId}/integrations/slack/**`, the frontend `/integrations/slack/callback` page, Slack event delivery and reconnect notifications.
**Related:** [Requirements](./requirements.md) R28, [Roles and permissions](./roles-docs.md), [API conventions](./api-conventions.md), [Authentication](./auth-endpoints.md), [Project lifecycle](./project-lifecycle-docs.md) (PMP-63), [Notifications](./notifications-docs.md), [Audit log](./audit-log-docs.md). Depends on PMP-58 / PMP-59 and PMP-63.

This document is the shared backend/frontend reference for Slack integration. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

The story: *As a project manager, I want to connect Slack channels to my project, so that my team sees important project updates in Slack without opening the platform.*

- **One-way integration.** Sprintory posts messages using Slack incoming webhooks. It does not read Slack messages.
- **Up to five channels per project.** The same Slack workspace/channel may be connected to several projects. Reconnecting an existing channel refreshes it without using another place.
- **Each channel has its own five event switches.** Changing one connection does not change the others.
- Scrum and Kanban are supported. Sprint events apply only to Scrum.
- Connections are either `CONNECTED` or `NEEDS_RECONNECTING`. Disconnecting removes the connection from the visible list and cancels pending delivery.
- A `COMPLETED` or `ARCHIVED` project is read-only. Only enabled lifecycle messages are posted in these states. An archived workspace is also read-only for integration management.
- No DMs, slash commands, task editing from Slack, chat synchronization, link previews, Teams/Discord integration or Marketplace publishing.
- Everyone in the destination Slack channel can see the posted updates, even if they cannot access the project. Opening a Sprintory link still requires authentication and project access.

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

// SwitchRequest (all five fields required)
{
  "sprintEvents": true,
  "taskDone": true,
  "projectLifecycle": true,
  "taskCreatedAssigned": false,
  "includeSubtasks": false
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
      "includeSubtasks": false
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
| Five switches | Required non-null booleans in PATCH. Send the entire current set with the changed value. |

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
- Choosing the same Slack team/channel in the same project preserves `id` and all five switches, updates metadata and credentials, sets `status: "CONNECTED"`, and updates the connected-by information and timestamp.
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
  "includeSubtasks": false
}
```

- **Who:** `INTEGRATION_MANAGE`, writable project/workspace.
- Send all five booleans, even when changing only one. Missing/null fields are validation errors.
- **Response `200`:** updated `Channel`. Use the returned values as the new UI state.
- Unchanged values produce no switch-change audit entry. Turning a switch off cancels matching pending messages; turning it on does not replay old events. Other channels are unaffected.
- Broken connections can have their switches edited, but will not send messages until refreshed. The connection must belong to this project and must not be disconnected; otherwise 404.

### 3.6 Disconnect a channel

`DELETE /api/v1/projects/{projectId}/integrations/slack/channels/12`

- **Who:** `INTEGRATION_MANAGE`, writable project/workspace.
- **Response `204`:** no body. Remove the channel from the list or reload settings.
- Erases Sprintory's stored webhook secret and cancels queued/claimed work. Previously delivered Slack messages remain. A repeat delete or foreign/missing connection returns 404.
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
| `taskCreatedAssigned` | Task created and assigned | Off | Task creation and later assignment to a person |
| `includeSubtasks` | Include subtasks | Off | Extends both task switches to subtasks |

- A task created with an assignee generates one creation/assignment message, not two. Initial assignment is distinguished from later assignment in the event.
- DONE → DONE does not send a message, even if the column changes. Renaming a column does not define whether it is DONE; category does.
- The actor's own actions are posted too. Automated overdue events do not need a human actor.
- Only enabled lifecycle events may be sent when the project is COMPLETED or ARCHIVED. Pending ordinary messages are cancelled at completion/archive and are not replayed after reopen/restore.
- Switches are evaluated at enqueue and before delivery. Disabled events do not accumulate for later replay.
- Task messages contain only the project name, task key/title, event, actor name and a link. Example: `[Mobile App] MOB-42 Login page was moved to Done by Sara`. The assignment event describes the assignment without exposing email addresses.
- Sprint and lifecycle messages contain the relevant project/event details and a project link. Descriptions, comments, attachments, archive/cancel reasons and email addresses are not included.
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
| 409 | `SLACK_NEEDS_RECONNECTING` | Test on a broken channel or a test that detects a broken connection |
| 429 | `SLACK_RATE_LIMIT` | Test cannot reserve channel delivery or Slack rate-limits the test |
| 502 | `SLACK_UNAVAILABLE` | Slack OAuth endpoint or message transport temporarily unavailable |
| 502 | `SLACK_DELIVERY_FAILED` | Test message rejected or cancelled before delivery |
| 503 | `SERVICE_UNAVAILABLE` | Slack configuration unavailable |

Ordinary task/sprint/lifecycle APIs do not return Slack transport errors. For failed authorization exchange, restart the flow instead of resubmitting the consumed state. For test failure, refresh connection status. For failed switch changes, keep the last confirmed state and allow retry.

---

## 6. Notifications and audit log

A permanently broken connection transitions to `NEEDS_RECONNECTING`, cancels its pending messages and notifies the current project managers once for that broken episode. Notification type: `SLACK_NEEDS_RECONNECTING`. The notification is about the project, not a particular task. Bell notifications use existing infrastructure; email is queued according to the recipient's `PROJECT_MEMBERSHIP` email preference. Reconnecting clears the episode so a later independent failure may notify again.

The following audit actions use the existing project audit context:

| Action | When |
| --- | --- |
| `SLACK_CHANNEL_CONNECTED` | New connection or refresh |
| `SLACK_CHANNEL_DISCONNECTED` | Local disconnection |
| `SLACK_SWITCHES_CHANGED` | Actual changes to the five switches |

Audit data contains channel identifiers and relevant switch changes, never the webhook URL, OAuth code, Slack access token or encryption key.

---

## 7. Frontend flows

### 7.1 Project settings > Integrations > Slack

- Load GET settings when opening the section and after connect, disconnect or failed test. Display workspace name, channel name, connected-by name, timestamp, status and the five switches on each connection. Render `NEEDS_RECONNECTING` as “Needs reconnecting”.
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

The callback page is frontend-owned. OAuth code exchange and webhook validation/storage are backend-owned.

### 7.3 Reconnect, switches, test and disconnect

- Needs reconnecting: show a Reconnect action that uses the same authorize/callback flow. Explain that the PM should choose the same Slack workspace/channel to preserve switches.
- Switches: send the complete five-boolean request, prevent overlapping saves for one channel and use the returned `Channel` to refresh it.
- Test: disable repeated clicks while the request is in flight; show success on 204 only. On failure show the API message and reload settings. Do not run automatic retries from the UI.
- Disconnect: confirm that future messages stop but past messages stay in Slack. On success remove the channel. If `configurationUrl` is available, expose it as an external Slack management link (`noopener noreferrer`); do not label it as a webhook.

---

## 8. Data model and delivery

Migration `V34__slack_integration.sql` adds the Slack connection, OAuth state, outbox and shared channel-rate tables and extends the audit/notification constraints. No new Maven dependency or permission is introduced.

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

Register one Slack app with bot scope `incoming-webhook` only, enable distribution, and configure the exact HTTPS redirect `{FRONTEND_URL}/integrations/slack/callback` in OAuth & Permissions. No Marketplace publication is required. Real OAuth testing uses the deployed HTTPS frontend or an HTTPS tunnel; ordinary HTTP localhost is not supported by this implementation.

| Environment variable | Purpose |
| --- | --- |
| `SLACK_CLIENT_ID` | Slack app client ID |
| `SLACK_CLIENT_SECRET` | Slack app OAuth client secret |
| `SLACK_ENCRYPTION_KEY` | Base64-encoded 32-byte encryption key |

Generate the encryption key once with `openssl rand -base64 32`. Keep it stable across instances and deployments. Rotation requires explicit re-encryption or reconnecting existing channels. Without valid configuration, the application starts and GET settings returns `configured: false`. `app.slack.worker-enabled=false` can disable the scheduled delivery/cleanup worker in tests.

The backend encrypts incoming webhook URLs using AES-256-GCM, with a fresh nonce and authenticated connection identity. Only exact HTTPS `hooks.slack.com` service URLs are accepted; HTTP redirects are disabled. Slack configuration URLs are separately validated and may be null. The Slack access token is discarded. OAuth state is stored as a hash and expired state is cleaned up periodically.

No incoming webhook URL, Slack token, encryption key or raw provider error body belongs in an API response, audit entry or log. Do not enable HTTP wire logging or SQL bind parameter logging in production. The webhook secret is not returned even to the PM or workspace admin. Ordinary connection display metadata and the validated configuration link are visible to eligible readers.

---

## 10. Known limitations

- Disconnecting, changing switches and project closure cancel pending work, and delivery rechecks eligibility immediately before HTTP. An HTTP request already in flight cannot be recalled; a narrow claim-to-send race remains. Messages already delivered to Slack stay there.
- Incoming webhooks do not offer an idempotency key. A lost success response or worker crash after Slack accepts the message can produce duplicates on retry. The outbox provides bounded at-least-once attempts, not an exactly-once delivery guarantee.
- Slack availability and its delivery limits are external. Giving up after the final attempt does not roll back the project action.
- Live Slack OAuth and full backend verification remain pending (see §11). This document describes the supplied implementation, not a claim that the acceptance criteria have already passed.

---

## 11. Implementation status

Backend base `ff968f7`; migration V34. Frontend implementation and acceptance testing are separate tasks. No frontend files are changed by the backend delivery.

| Area | Status |
| --- | --- |
| Channel management, OAuth, encryption, permissions and audit | Implementation prepared |
| Event selection, transactional enqueue, delivery, retries and broken-channel notifications | Implementation prepared |
| Java 17 syntax parsing | 29 changed Java files passed |
| Standalone encryption/message-formatting assertions | 17 passed |
| JUnit, full compilation and PostgreSQL migration execution | Pending local verification |
| Real Slack OAuth and delivery | Pending integrated testing |

Run on the complete backend checkout:

```bash
bash ./mvnw -Dtest='Slack*Test,TaskApiServiceTest,SubtaskServiceTest,TaskStatusHistoryServiceTest,NotificationListenerTest,NotificationEmailsTest,AuditLogServiceTest' test
bash ./mvnw clean verify
```

The Maven distribution could not be downloaded in the implementation environment. No full Maven test count is claimed.

Acceptance checks: OAuth connect/cancel/expired or replayed state; role and lifecycle access; five-channel limit and refresh; independent switches and subtask filtering; task creation deduplication and DONE transitions (including GitHub); daily overdue and lifecycle events; plain-text rendering and absence of secrets; transaction rollback; transient failures and rate limits; disconnect with queued work; broken channel notification and reconnect. Include two channels in one project and one destination shared across two projects. Use a stub transport in automated tests, real Slack only for integrated acceptance checks.
