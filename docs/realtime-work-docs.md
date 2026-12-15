# Sprintory — Real-time board and backlog (SPR-179)

**Status:** backend and frontend implementation prepared; full Maven/PostgreSQL and browser acceptance verification required before merge. **Related:** [Tasks](./tasks-docs.md), [Board](./board-docs.md), [Sprints](./sprints-docs.md), [Notifications](./notifications-docs.md), [API conventions](./api-conventions.md).

## 1. Overview

Board and Backlog receive invalidations via server-sent events (SSE). Existing REST reads remain authoritative; no task data is sent on the stream. Works for Scrum and Kanban, including Viewers and read-only projects. Other tabs and projects are unaffected. Changes committed by normal APIs, imports, GitHub and bulk database updates use the same mechanism. Rolled-back transactions emit nothing.

## 2. Endpoint

`GET /api/v1/projects/{projectId}/work-stream`

Authenticated with the access cookie, requires `VIEW_WORK`. A caller outside the visible project gets 404; a visible workspace admin without work access gets 403. Response `200`, `Content-Type: text/event-stream`, `Cache-Control: no-cache`, `X-Accel-Buffering: no`. The stream carries no secrets or task contents.

```text
retry:3000

 event:work-changed
 data:{}
```

(Actual SSE fields have no leading space.) A `work-changed` event means reload board/backlog, current filter matches and milestone options. A `access-revoked` event means close the stream and refresh access; no subsequent work events. Keep-alive comments every ~25 seconds. A stream closes after ten minutes; EventSource reconnects. No event replay; refresh upon every successful connection. Five streams per user; oldest closes when exceeded. No mutation endpoint or extra permission.

## 3. Delivery and concurrency

PostgreSQL `LISTEN/NOTIFY` is used as a commit-aware invalidation signal. Triggers cover tasks (including subtasks), board columns, sprints, project membership, projects, milestones, dependencies, task labels and GitHub links. Identical notifications for one project in one transaction are coalesced by PostgreSQL. The listener holds one database connection per running backend; notification delivery is outside the mutation request. On listener disconnect, close all streams; reconnect and invalidate all current subscribers. The stream rechecks membership and permissions before each invalidation/heartbeat, including workspace membership and enabled account. There is no persistent event history. A temporary listener outage is recovered by a full reload after reconnection. No task content or actor identity is published.

## 4. Frontend integration

- Use existing cookie-based `EventSource` with credentials and the shared authentication refresh mechanism.
- One stream for the mounted Board or Backlog; close on unmount/project switch. Reconnect and reload even if no event was received.
- Coalesce bursts; defer refresh while dragging, awaiting a move result/confirmation, or an existing load is running. Preserve current lists, filter state and open dialogs during a normal reload. The server wins after a successful mutation.
- No polling of tasks, no optimistic remote patch application, no toast for each remote update. Other pages retain their existing refresh behaviour.
- If the user loses access, stop the stream and recheck project access. The normal REST authorization still applies.

## 5. Verification

Run `bash ./mvnw clean verify` and frontend `npm test`, `npm run build`. Browser acceptance: open two authenticated tabs on one project; create/edit/move/delete/restore tasks and subtasks, change sprint and board columns; verify both refresh without losing filters; drag while the other tab edits; disconnect/reconnect the network; verify no cross-project events and no events after membership removal. Test a GitHub PR update and rolled-back mutation. Verify proxy buffering is disabled on the actual deployment.

**Migration:** V33 (V32 reserved for Slack). Confirm migration order with the team before deployment.
