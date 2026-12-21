# Real-time board and backlog

The work stream is Server-Sent Events, separate from project-chat STOMP and notification SSE. GET /api/v1/projects/{projectId}/work-stream is authenticated and membership/VIEW_WORK scoped. Clients receive work-changed invalidations with an empty body, not a full board snapshot; refetch the board/backlog and relevant open task data with ordinary authorized REST calls. On access-revoked, close the stream and discard private data. Heartbeats keep the connection alive and recheck access.

V32 database triggers issue PostgreSQL NOTIFY sprintory_work_changed on relevant work/member changes. PostgreSQL delivers notifications only after commit; rolled-back operations do not invalidate. ProjectWorkListener holds one LISTEN connection per instance and deduplicates project IDs per poll; this fans out invalidations to all listening backend instances. The stream registry is in memory (five per user and 200 per instance, ten-minute timeout, ~25-second heartbeat, oldest evicted at cap). On listener failure all clients are disconnected; listener retries and invalidates all on resubscription. Reconnect after restart/network loss and perform a full refetch. Do not treat notifications as an authoritative order or replay log. Keep the proxy SSE read timeout/buffering configuration suitable for long connections and preserve access rechecks.

## Implementation reference

- REST: [Board columns](reference/api/board-columns.md).
- [project DTOs and enums](reference/dto/project.md).
- [ProjectWorkStreams](../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreams.java).
- [ProjectWorkListener](../src/main/java/team/sprintory_backend/project/live/ProjectWorkListener.java).
- [ProjectWorkStreamAccess](../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreamAccess.java).
- [ProjectWorkStreamController](../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreamController.java).
- Related: [board-docs](board-docs.md), [project-chat-docs](project-chat-docs.md), [notifications-docs](notifications-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
