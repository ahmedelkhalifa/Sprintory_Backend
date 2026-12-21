# R26 — Project chat and multiple channels

**Status:** single-channel backend (PMP-137) implemented; frontend originally PMP-139. Multiple project chat channels: implementation contract and patch, 21 Dec 2026. V42; full verification and deployment pending.

**Scope:** project team chat, not AI Assistant conversations. Works in Scrum and Kanban. Private channels, DMs, channel-level membership, permanent channel deletion, moving messages between channels, Slack synchronization and chat attachment uploads are out of scope. Existing TipTap content, mentions, history, editing, soft deletion and notification preferences remain supported.

## 1. Model and business rules

All projects have exactly one permanent **General** channel. New projects create it atomically at project creation; the migration backfills it for every existing project and moves its existing messages there without changing their IDs, content, timestamps or authors. Other channels organize project discussions by topic. Each message belongs to exactly one channel and cannot be moved.

- All actual project members, including Viewers, see all active and archived channels. Channel access is never granted merely by holding a workspace admin role.
- A project member with `EDIT_SETTINGS` can create, rename, archive and restore channels (PM or workspace admin who is also a member). This reuses the established permission matrix; no hard-coded role checks or new permission.
- The display name is trimmed, non-blank, single-line and at most 60 characters; leading/trailing whitespace is discarded, control characters are rejected. Compare names case-insensitively within one project. Different projects may reuse a name. An archived channel reserves its name.
- General cannot be renamed or archived, even by an administrator. Its ID is the stable default, not its name.
- Archiving is reversible and preserves history and unread cursors. No hard-delete endpoint. Archived channels are read-only: no new messages, edits, or message deletes.
- Completed or archived projects and archived workspaces remain readable wherever existing access permits. Channel mutations and message mutations are refused; recording one's own read position is permitted because it changes personal read state only.
- Existing member removal rules apply immediately to REST, new subscriptions and outbound socket deliveries. A rejoining member does not regain a former read cursor.

### 1.1 Permission matrix

| Action | Permission |
| --- | --- |
| List channels, history, message lookup, subscribe, record own read position | Actual membership + VIEW_WORK |
| Create, rename, archive, restore | Actual membership + EDIT_SETTINGS + writable project/workspace |
| Send, edit own undeleted message, delete own message | Actual membership + COMMENT + writable project/workspace and active channel |
| Delete another author's message | COMMENT + MODERATE_COMMENTS, with the same active checks |
| Edit another author's message | Never |

A project that does not exist or is invisible returns 404. Following the existing chat convention, a workspace admin without project membership is refused (403); a missing channel or message, or one belonging to the wrong project/channel, returns 404. No lookup is by a bare message ID or channel ID.

## 2. Authentication

The normal HTTP access JWT is in an HttpOnly cookie, inaccessible to browser JavaScript. An authenticated client first calls:

```http
POST /api/v1/chat/socket-token
Cookie: (existing Sprintory session cookies)
```

Response: `{ "token": "<short-lived JWT>", "expiresInSeconds": 120 }`. This purpose-limited token is only accepted on STOMP `CONNECT` and is not a REST access token. Keep it in memory; fetch a fresh one for **every reconnect**.

Native WebSocket endpoint: `ws://localhost:8080/ws/chat`, or `wss://.../ws/chat` under HTTPS. STOMP `CONNECT` header: `Authorization: Bearer <token>`. The origin must match backend `app.frontend-url`.

## 3. REST contract

All routes use the established session cookies. The project-scoped base is `/api/v1/projects/{projectId}/chat`. IDs are positive integers. UTC timestamps use ISO 8601. Existing API error shape and status codes apply ([api-conventions.md §4](./api-conventions.md#4-standard-error-responses)).

### 3.1 Channel management and read state

| Method | Path (relative to base) | Request | Success |
| --- | --- | --- | --- |
| GET | /channels | — | 200 ChatChannelsResponse |
| POST | /channels | { "name": "Development" } | 201 ChatChannelResponse |
| PATCH | /channels/{channelId} | { "name": "Backend" } | 200 ChatChannelResponse |
| POST | /channels/{channelId}/archive | — | 200 ChatChannelResponse |
| POST | /channels/{channelId}/restore | — | 200 ChatChannelResponse |
| POST | /channels/{channelId}/read | { "throughMessageId": 123 } | 200 ChatReadResponse |

List includes both active and archived channels. General first, remaining active channels sorted case-insensitively by name then ID, then archived channels in the same order. `canManage` combines permission, membership and lifecycle state; `canPost` is channel-specific. Counts are private to the current caller.

```json
{
  "defaultChannelId": 10,
  "canManage": true,
  "unreadCount": 4,
  "channels": [
    {
      "id": 10,
      "projectId": 42,
      "name": "General",
      "defaultChannel": true,
      "archivedAt": null,
      "createdAt": "2026-12-21T08:00:00Z",
      "canPost": true,
      "lastReadMessageId": 120,
      "unreadCount": 1
    },
    {
      "id": 11,
      "projectId": 42,
      "name": "Development",
      "defaultChannel": false,
      "archivedAt": null,
      "createdAt": "2026-12-21T08:05:00Z",
      "canPost": true,
      "lastReadMessageId": null,
      "unreadCount": 3
    }
  ]
}
```

Mutation responses use the same single-channel shape. Archive/restore are idempotent (still require authorization and a writable project); an archived channel must be restored before it can be renamed. Duplicate names are a conflict, not a second channel. Renaming to the same normalized name is allowed for the same channel, including a change in capitalization, except General.

**Errors:**

| Code | HTTP | When |
| --- | --- | --- |
| BAD_REQUEST | 400 | Blank/too-long/invalid name or malformed request/cursor |
| ACCESS_DENIED | 403 | Caller lacks the required permission or is an admin without membership |
| RESOURCE_NOT_FOUND | 404 | Project/channel/message inaccessible or wrong parent |
| CONFLICT | 409 | Duplicate channel name, General rename/archive, archived channel mutation, completed/archived project |
| WORKSPACE_ARCHIVED | 409 | Workspace read-only |

Use the same codes in the STOMP error queue. No speculative custom notification/audit enums are necessary for the basic channel API.

### 3.2 History and message navigation

`GET /channels/{channelId}/messages?limit=50&before={oldestReceivedMessageId}`

- Same cursor semantics as the existing endpoint: limit 1..100 (default 50); positive exclusive before ID; rows oldest first; deleted tombstones retained.
- Response: `{ "messages": [...], "nextBefore": 123, "hasMore": true }`. `nextBefore` is null when no older page exists. Each message includes its channel ID.
- History never changes read state automatically. A frontend fetching history for a background tab cannot mark it read.
- `GET /channels/{channelId}/messages/{messageId}` returns one message (including a deleted tombstone) using the existing message shape; same membership and channel checks.
- For deep links to a historical message, use `GET /channels/{channelId}/messages?at={messageId}&limit=50`: the inclusive anchor must exist in the channel, the page ends at the anchor, and the normal older-page cursor remains available. Do not combine `at` with `before`. The client highlights the anchor and offers **Back to latest**; historical navigation does not imply that later messages were read.

`GET /messages` remains as the legacy endpoint and resolves to General only, never a combined history. It returns the additive channelId field; preserve other fields and pagination behavior.

### 3.3 Unread positions

Each member has a monotonic last-read message ID per channel. IDs compare only within the selected channel even though the existing message sequence is global. One channel or one user never changes another's cursor.

- Count committed, non-deleted messages newer than the user's position; exclude the caller's own messages. Messages whose original author account was deleted still count normally.
- On migration, initialize existing General histories as read up to their latest existing ID to avoid a misleading flood of old unread messages. This does not mark existing bell notifications as read. New members start with pre-join messages read; messages become unread from joining onward. New channels start empty.
- `throughMessageId` must identify a committed message in this channel (a deleted tombstone is allowed). Update to max(stored, submitted); stale or duplicate requests never move backward. A null cursor represents no observed message. No arbitrary future ID is accepted.
- Archive suppresses the channel's count (zero in active badges), but preserves its cursor. Restore recalculates unread from the retained cursor. No read row or badge for removed members.
- Response to mark-read:

```json
{
  "channelId": 11,
  "lastReadMessageId": 123,
  "unreadCount": 0,
  "projectUnreadCount": 1
}
```

- The project total is the sum of its active channels; bell unread counts are independent.
- For the Chats overview or navigation badges, `GET /api/v1/chat/unread-counts?workspaceId=4` returns `{"projects":[{"projectId":42,"unreadCount":4}]}` for the caller's actual project memberships in that workspace (zero-count projects may be included). Missing/inaccessible workspace follows existing workspace rules. Aggregate with grouped queries rather than loading message bodies or one query per channel/project.
- Reconcile with the authoritative server count on opening the page, reconnecting and window focus. Another tab's read position is reflected on refresh/focus; cross-device read receipts or typing/presence are not part of this story.

## 4. STOMP contract

The native WebSocket, token endpoint, 120-second chat-purpose credential and error queue are unchanged. Message bodies continue using TipTap JSON objects.

### 4.1 Channel-specific destinations

| Action | Destination | Payload |
| --- | --- | --- |
| Subscribe (selected channel) | /topic/projects/{projectId}/chat/channels/{channelId} | — |
| Subscribe (channel list invalidation) | /topic/projects/{projectId}/chat/channels | — |
| Subscribe (errors) | /user/queue/errors | — |
| Send | /app/projects/{projectId}/chat/channels/{channelId}.send | { "content": { "type": "doc", "content": [...] } } |
| Edit | /app/projects/{projectId}/chat/channels/{channelId}.edit | { "messageId": 123, "content": { "type": "doc", "content": [...] } } |
| Delete | /app/projects/{projectId}/chat/channels/{channelId}.delete | { "messageId": 123 } |

A successful send/edit/delete emits the existing ChatChanged event after commit, now explicitly scoped by both projectId and channelId:

```json
{
  "type": "CREATED",
  "projectId": 42,
  "channelId": 11,
  "defaultChannel": false,
  "message": {
    "id": 123,
    "projectId": 42,
    "channelId": 11,
    "authorId": 7,
    "authorName": "Jane Doe",
    "content": {"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Hello!"}]}]},
    "createdAt": "2026-12-21T08:10:00Z",
    "editedAt": null,
    "deleted": false,
    "mentions": []
  }
}
```

Types are still CREATED, EDITED and DELETED. Deleted messages have content null, deleted true, mentions []; show "Message deleted". An edited, non-deleted message shows "(edited)". Mention display names retain the shared current-name contract. No success frame separate from the committed message event.

The channel-list topic sends **invalidation only**, not a message body or somebody else's unread count:

```json
{"type":"CHANNEL_CHANGED","projectId":42,"channelId":11}
```

Emit this on committed create, rename, archive, restore, message creation and message deletion (which can change counts). Client debounces/refetches the channel list or workspace aggregate as needed; list and selected-channel event ordering is not guaranteed. A client on the Chats overview may subscribe to this metadata topic for displayed projects to refresh badges; no need to subscribe to all message topics. All subscriptions use the existing membership enforcement.

### 4.2 Legacy clients and rollout

Old destinations `/topic/projects/{projectId}/chat` and `/app/projects/{projectId}/chat.send|edit|delete` remain available during backend/frontend rollout, permanently resolving to General for this contract. General message changes are delivered there and on its new channel-specific topic; non-General content must never reach the old topic. The new client subscribes only to the new destinations; never subscribe to both copies and render duplicates. A legacy edit or delete of a non-General message is refused with 404, even if it is in the same project.

Backend first, then frontend. New client requires the channel endpoints; if deployment rolls back the frontend, legacy General remains usable. A backend application version before this migration is not a supported rollback target after the NOT NULL channel constraint is installed; roll forward or restore from an agreed backup.

### 4.3 Security and errors

- Keep the socket destination allowlist exact. Authenticate the existing short-lived token on CONNECT. Channel-specific SUBSCRIBE checks membership and that the channel belongs to that project (archived history subscriptions allowed). Metadata SUBSCRIBE checks membership.
- SEND prechecks current permission and project access. The service revalidates membership, scoped channel/message and active state inside its write transaction; serialize archive/restore and message writes with the project lifecycle lock and consistent lock order. Never trust a client-supplied user ID.
- Every outbound MESSAGE to a project/channel topic rechecks current project membership and the route's project/channel consistency; removed members get no subsequent deliveries. Do not expose other users' private unread state.
- Keep the existing session-specific `/user/queue/errors`. Failed service mutations produce the REST-shaped error with the destination as path, sent only to the sending session; no committed event. Preserve draft on rejection. Add the archived-channel conflict to both REST and STOMP mappings.
- Invalid token, unauthorized subscription or unsupported destination yields a STOMP ERROR and closes the socket, as before. Refresh the chat token on reconnect. Invalid rich text returns INVALID_RICH_TEXT; invalid mentions return INVALID_MENTION, both 400. Unknown/foreign message or deleted-message edit returns RESOURCE_NOT_FOUND (404). An author's/moderator's repeat delete is idempotent only in an active channel.
- Maintain the existing single backend instance assumption for the in-memory STOMP broker and session map; this story does not add a distributed broker.

## 5. Rich-text and mention handling

Chat uses the **same** `RichTextParser` as comments and task descriptions. The canonical full list of supported nodes, marks, attribute behavior, and errors is [`mentions-docs.md` §2](./mentions-docs.md#2-rich-text-format). Key points:

- Supported nodes: `doc`, `paragraph`, `heading` (level 1–3), `bulletList`, `orderedList` (`start`), `listItem`, `blockquote`, `codeBlock` (`language`), `horizontalRule`, `text`, `hardBreak`, `mention`.
- Marks: `bold`, `italic`, `underline`, `strike`, `code`, `link` (`href` must use `http:`, `https:` or `mailto:`). Default editor extras such as `class`, `target`, `rel` and unknown attributes are **dropped**, not rejected. Unknown nodes/marks, unsafe URLs and invalid document structure are **rejected** with `INVALID_RICH_TEXT`.
- Mentions: `{"type":"mention","attrs":{"kind":"user","id":"31","label":"Damir"}}` or `kind:"team"` with the team's ID. Missing `kind` defaults to `user`; the ID is stable and the label is display fallback only.
- Newly added mentions are checked with `MentionService`, returning **`INVALID_MENTION`** for an outside-project user or a team with no members in this project. `@team` expands to **members of that team who are also current project members**. An old retained mention is allowed when editing after its user has left; compare the previous text before applying validation.
- On edit, only **newly added** user/team references generate `ProjectChatMentioned`. An unchanged body, a removed mention or editing unrelated text does **not** trigger another mention event. The event carries deduplicated IDs; the notification listener excludes the author.
- A message must not be blank and can contain at most **10,000 plain-text characters**. The shared parser imposes a depth limit of 20 and 50 distinct mentions. Chat does not maintain its old separate 400-node/15-depth rejection rules.
- HTML is never stored; literal `<script>` is harmless text. **Frontend must render TipTap JSON structurally and never use `dangerouslySetInnerHTML`.**

## 6. Notifications and deep links

Retain `ProjectChatMentioned` as a separate event (never a nullable task in Mentioned). Extend it with channel ID/name in addition to the existing project, actor, message ID, newly mentioned user IDs and plain text. Publish in the same send/edit transaction. Reuse MENTIONED, the MENTION preference, deduplicated team expansion, author exclusion and only newly added mentions. Ordinary messages do not create a bell or email notification.

Persist nullable `chat_channel_id`, `chat_channel_name`, `chat_message_id` snapshots on notifications, consistent with task/sprint snapshots (no FK; an old notification may outlive its target). New chat mention text: "Jane Doe mentioned you in #Development in the Mobile App project"; retain the existing safe 200-character excerpt and subject limits. New email links go directly to the channel and message using configurable frontend chat path; never use channel names as identifiers.

Extend the existing open-notification response with a CHAT kind and nullable channelId/messageId fields. Other target kinds remain unchanged. The bell row may retain the channel name in its message; no new bell type.

```json
{
  "kind": "CHAT",
  "workspaceId": 4,
  "projectId": 42,
  "taskId": null,
  "taskKey": null,
  "sprintId": null,
  "channelId": 11,
  "messageId": 123
}
```

UI route: `/workspaces/{workspaceId}/projects/{projectId}/chat?channelId={channelId}&messageId={messageId}`; share it between the bell and email using the existing notification link configuration style. The existing workspace guard redirects numeric workspace IDs to slugs and preserves the query string.

On opening a notification, verify current membership and that the referenced channel and message belong to this project. A deleted message still opens its tombstone; an archived channel still opens read-only. Missing/inaccessible target returns 404; notification stays marked read as in the existing contract. Existing notifications with no channel/message snapshot retain PROJECT behavior. Historical notifications cannot reliably be reconstructed because the old notification row did not store the message ID. Do not manufacture such IDs.

## 7. Persistence, transaction boundaries and migration

Follow existing package layout under chat/{models,repositories,services,controllers,dto,events,websocket}. Reuse ChatService, rich-text parser, mention handling, and workspace/project lifecycle checks. Keep channel management separate from message handling.

Migration: V42__project_chat_channels.sql (source base 29a34ac, ends at V41). Check merge order again before deployment; do not rewrite V12. One transactional migration:

1. Create `project_chat_channels` (id, project_id FK, name, is_default, created_at, archived_at). ON DELETE CASCADE with project. Unique per project and normalized name (case-insensitive index); partial unique index for one default; constraint prohibits archiving/renaming General as a default. Enforce at least one default through the migration and an AFTER INSERT trigger on projects, in the project creation transaction, including alternate creation paths.
2. Insert General for all existing projects, including completed/archived projects; add nullable `channel_id` to project_chat_messages, backfill from each row's own project General; verify no unmatched rows, then make it NOT NULL. Preserve existing message PK and other fields. Use a composite FK on (project_id, channel_id) to enforce that a message's channel belongs to its project; unique supporting key on channels. Add index (channel_id, id DESC) for paginated histories; consider a partial index for non-deleted unread messages.
3. Create `project_chat_read_states` keyed by channel and current project membership (project_id, user_id or project_member_id). Both membership and channel references must belong to the same project, enforced by composite FKs or equivalent constraints. Cascade on membership removal and project/channel removal. Store last_read_message_id nullable and updated_at; don't create per-message read receipts. Seed General positions for existing memberships from max existing message IDs in those projects; no changes to notification read_at. An AFTER INSERT trigger on project_members seeds current channels from committed history for every membership-add path; newly created empty channels use sparse read rows. Composite foreign keys tie read positions to current project membership and channel.
4. Add nullable notification snapshots as in §6; leave older rows intact.
5. Verify exactly one General per project, all messages have matching project/channel, counts/grouping remain correct, and no existing history was lost.

Message writes and channel-management writes participate in normal project lifecycle locking (project first, then channel if separately locked); validate active channel in the same transaction. Use DB uniqueness to prevent concurrent duplicates and map the specific constraint to CONFLICT. Upsert read cursors monotonically; ensure concurrent removal is handled as not found rather than creating inaccessible rows. Emit socket frames only after the transaction commits; no message event/mention notification on rollback.

Keep indexes and grouped projections scoped by project/channel/member. List pages and the aggregate badge endpoint must not perform an N+1 query per channel/project. Do not add a second message store, a second authentication mechanism, or a new chat server. Channel mutations are distinct from AI proposals and Slack notifications.

## 8. Frontend contract

Reuse the existing Chat tab, editor, mention picker, safe JSON rendering, STOMP client and message components. Match Sprintory's existing visual language. No new standalone global chat app.

- Left sidebar: General first; alphabetically sorted active channels and their unread badges; archived channels in a collapsed section. Channel names as plain text; truncate long names visually with full accessible label. Responsive layout collapses the list on narrow screens.
- Project Chat opens General when no channel ID is provided. Channel selection updates the URL; browser back/forward and notification deep links select the corresponding channel. An invalid explicit ID shows not found rather than silently posting to General. A historical message opens its anchored page with a highlight and Back to latest.
- New channel and channel menu (Rename, Archive or Restore) visible only when canManage, not for immutable General. Rename unavailable for archived channels until restored. Archive confirmation explains that the history remains, but posting stops. Keep selected channel after rename/archive/restore; archived selection has read-only banner.
- Channel message history/cache keyed by projectId + channelId, never a shared global array. Switch selected subscription and cancel or discard stale history requests; a late response from the former channel must not populate the new one. Keep drafts per channel. Use the actual selected channel ID when sending/editing/deleting; no fallback to previous selection.
- Subscribe to the channel metadata topic while viewing a project and to the selected channel for content. Subscribe before loading history, merge and deduplicate by message ID, reconcile edits/deletes, and recover missed events by refreshing on reconnect. Metadata events invalidate relevant server queries; don't increment unread blindly on duplicate events. Preserve the existing composer error/retained draft behavior. Never show deleted content or unsafe HTML.
- Mark read only when the Chat view is foreground/visible and the user has reached the latest rendered message in that channel; send the highest observed committed ID, not a future guessed ID. Debounce/coalesce calls; use the authoritative response. Loading historical or background pages does not mark unseen newer messages read. No new unread indicators for own messages.
- Composer active only when canPost and live connection available on the latest page. A deep-linked historic page offers Back to latest before writing. Viewers and read-only/archive states retain browsing, mentions rendering and pagination. If authorization or lifecycle changes mid-session, handle refusal, refresh state, unsubscribe from inaccessible content.
- Navigation/Chats overview badge uses active-channel total; separate from notification bell. Refetch on focus, reconnection, committed channel invalidations and successful read acknowledgements. Channel archive does not imply marking notifications read.

## 9. Acceptance and verification

Regression baseline: existing ChatServiceTest, ChatSocketSecurityTest, ChatStompControllerTest, ChatStompIntegrationTest, MentionIntegrationTest, NotificationListenerTest and NotificationEmailsTest. Add channel-focused tests without removing old legacy coverage.

| Area | Required verification |
| --- | --- |
| Migration | Existing General history preserves original IDs, timestamps, deleted tombstones, authors and mentions; closed projects backfilled; new project has exactly one General; old notifications still open project |
| Channel management | PM and member-admin allowed; Developer/Viewer/non-member denied; General protected; duplicate/case/whitespace and concurrent duplicates refused; same name across projects allowed; archive/restore preserves history |
| Message scope | Independent histories and pagination; wrong project/channel IDs fail; legacy client sees only General; edit/delete authorization and soft-delete unchanged |
| Live delivery | Two real STOMP clients on same channel receive one committed event each; different channel clients do not receive its content; metadata invalidation works; removed members and forged subscriptions denied; rollback produces no broadcasts |
| Archived/lifecycle | Archive refuses all message writes and allows reads; restore re-enables; completed/archived project and archived workspace refuse channel/message mutations |
| Read state | Per-user/channel independence; own and deleted messages excluded; migration/new-member baseline; stale/duplicate ack and concurrent acks monotonic; wrong message denied; archive excluded from project badge; membership removal; other channel unaffected |
| Mentions | Existing mention preferences and recipient validation, one notice per new mention; new CHAT target and email route include correct IDs; archived channel/deleted tombstone opens; inaccessible target 404 and notification remains read |
| Frontend | Channel sidebar and action gating, correct routing/deep links, stale fetch isolation, reconnect/dedupe, unread badge reconciliation, archived read-only, draft retention and safe message rendering |

Run from backend root with Docker available (PostgreSQL Testcontainers): `bash ./mvnw clean verify`. Frontend: run the existing test and build scripts from package.json, then manual two-user channel/unread/mention tests. Do not mark the story complete before the new tests pass.

**Spring Boot 4 executor setting:** retain `spring.task.execution.mode=force` for the notification SSE executor; WebSocket config must not break SSE startup.

## 10. Companion documentation and rollout checklist

- This document replaces the earlier single-channel contract, retaining its original authentication, rich-text, moderation and legacy routes. It is the authoritative proposed contract for both repositories.
- When implementing, update docs/notifications-docs.md §§2, 3.3, 5 and email links for CHAT target and nullable snapshot data; preserve previous historical decision entries.
- Update docs/requirements.md R26 description to include multiple named channels and independent unread state.
- Update docs/roles-docs.md to explain channel management uses EDIT_SETTINGS plus actual project membership; no new permission.
- Update CLAUDE.md Project chat section with migration number, default General, per-channel cursor and destinations, legacy General compatibility, membership/lifecycle checks and mention navigation.
- Recheck current main and next Flyway version before editing or applying the migration. Keep contract and code together in the implementation PRs. Verify deployment of backend before frontend.

**Decision log (21 Dec 2026):** public project channels only; General permanent; archive instead of delete; case-insensitive 60-character names; existing chat authorization and EDIT_SETTINGS; personal read cursor independent of notification read state; existing history initially read; legacy clients resolve only to General; separate channel message and project metadata topics; deep-link notification target carries stable IDs. No changes to AI chat, Slack or the underlying message format.
