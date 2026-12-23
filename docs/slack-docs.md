# Slack outbound integration and file sync

## Connection
Project members can inspect settings without secrets. Connecting/disconnecting, changing event switches and testing require INTEGRATION_MANAGE and writable project; service rechecks permissions on OAuth callback. OAuth state is short lived and bound to the initiating caller/project. Slack returns to the HTTPS frontend callback; configure SLACK_CLIENT_ID, SLACK_CLIENT_SECRET and stable Base64-encoded 32-byte SLACK_ENCRYPTION_KEY. Missing config disables Slack. Five connected channels per project; reconnecting the same channel refreshes it without resetting switches. The same channel can be connected to more than one project. Disconnect removes our secret and stops pending work; do not revoke all workspace tokens.

Webhooks and file credentials stored AES-GCM encrypted. The message path needs incoming-webhook; file sync requires files:write and the appropriate bot credential. No secret URL/token in responses, audit or errors. Show configuration URL, not webhook URL. Keep encryption key across deployment or data cannot be decrypted; never log it.

## Notifications and queue
Per-channel switches: sprint events (Scrum), task done (crossing from non-DONE to DONE, including GitHub move), project lifecycle, task created/assigned and include subtasks. Default on for sprint/done/lifecycle, off for created/assigned/subtasks. Task creation with assignee does not post two events. Closed project permits lifecycle messages only; actor is included even for own actions. Escape Slack formatting in names/titles; send only event facts and authenticated app links, no comments, email, descriptions or cancellation/archive reason. An inaccessible or removed Slack channel is marked Needs reconnecting; stop delivery and notify PMs once.

V35–37 persist connection state, encrypted bot credentials, message/file outboxes. Enqueue in the same action transaction so rollback discards the event; workers claim committed rows, rate-limit and retry transient errors using bounded schedules and Retry-After. Permanent connection failures are not retried. Generation fencing prevents stale jobs after reconnect/disconnect. Do not call Slack from a domain mutation transaction.

## Files
Opt-in file sync queues only newly uploaded project-wide files using AttachmentService and StoredProjectFileSource (project-file repository and shared storage). Limit 20 MiB; source deletion cancels pending shares. Task uploads, logos, avatars, old files and deletion mirroring are excluded. Background upload uses Slack external file transfer flow; temporary files are cleaned, credentials are not exposed. Files/messages already delivered remain on Slack; no reading Slack, private DMs, Slack commands or synchronization of project chat. OAuth setup: HTTPS frontend redirect, public distribution if used by multiple workspaces; Marketplace publication not required for this deployment. Test with a separate Slack workspace/channel.

## Implementation reference

- REST: [Slack integration](reference/api/slack-integration.md).
- [slack DTOs and enums](reference/dto/slack.md).
- [SlackService](../src/main/java/team/sprintory_backend/slack/services/SlackService.java).
- [SlackWorker](../src/main/java/team/sprintory_backend/slack/services/SlackWorker.java).
- [SlackFileWorker](../src/main/java/team/sprintory_backend/slack/services/SlackFileWorker.java).
- [SlackFileQueue](../src/main/java/team/sprintory_backend/slack/services/SlackFileQueue.java).
- [SlackEventListener](../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java).
- [StoredProjectFileSource](../src/main/java/team/sprintory_backend/slack/services/StoredProjectFileSource.java).
- [AttachmentService](../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java).
- Related: [integrations-docs](integrations-docs.md), [project-files-docs](project-files-docs.md), [notifications-docs](notifications-docs.md), [deployment](deployment.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
