# Backend architecture and operational boundaries

## Runtime
Spring Boot 4.1.1, Java 17, Spring Security 7, Maven, PostgreSQL 16, Spring Data JPA and JdbcTemplate/native queries where appropriate. Flyway owns schema creation and changes; Hibernate validates on startup. The frontend is a separate application and repository; no frontend assets are served by this backend. Standard deployment is one backend process on a VPS with PostgreSQL and an HTTP reverse proxy; email, GitHub, Slack, optional AWS S3 and optional AI model are external systems.

~~~mermaid
flowchart LR
  UI[Separate browser frontend] -->|Cookie REST and SSE| MVC[Spring controllers]
  UI -->|Scoped STOMP JWT| WS[Chat WebSocket]
  MVC --> Services[Domain services]
  WS --> Services
  Services --> Auth[Workspace and project access]
  Services --> DB[(PostgreSQL / Flyway)]
  Services --> Storage[Local files or private S3]
  Services --> Events[Transaction events / durable queues]
  Events --> Workers[Workers / committed live updates]
  Workers --> External[SMTP / Slack / GitHub]
  MVC --> Agent[Assistant runner]
  Agent -->|Caller-scoped read tools| Services
  Agent -->|Preview| DB
  Agent --> Model[Configured LLM]
~~~

## Code organization
All production Java is under src/main/java/team/sprintory_backend. Feature packages have controllers, DTOs, services, repositories and models; common/ holds shared helpers, security/ handles authentication, config/ wiring, exceptionHandler/ error advice, audit/ metadata and audit services. The assistant has nested engine/agent/chat/summary packages. The [source/test map](reference/implementation.md) links actual classes. Services own transactions, permissions and business rules. Controllers translate HTTP/STOMP input and errors; DTOs shield persistence; repositories enforce scope/queries/locks. Pure calculators accept facts/date and return values; reuse them in dashboards, reports and Assistant.

## Transaction and data consistency
Project lifecycle checks lock the database state for writes; task ranks, sprint transitions, milestone/board changes, allocations and last-manager checks serialize on the appropriate row. Time entries lock project before workspace/user advisory key. Retro changes lock retro then project. Proposal apply locks project before proposal; conversation deletion lock order project/conversation/proposals. Read-time reports and insights use repeatable-read snapshots. Database checks are the final defense for uniqueness, FKs and enum values. Native reads must implement soft-delete predicates explicitly; JPA SQLRestriction does not affect a native query. See [migrations](reference/database.md).

## Cross-process effects
Persist domain state and the notification/Slack outbox in the same transaction. GitHub webhook first verifies signature and persists an inbox; a worker processes deliveries. Email/Slack failures should not roll back normal work. Bell SSE and chat STOMP publish after commit via Spring events. Their subscriber registries are local to the backend instance, without a shared broker. Board/backlog SSE instead uses PostgreSQL transactional NOTIFY (V32) and one LISTEN connection per backend instance to fan out committed invalidations; no replay log is kept. Reconnect and use REST to refresh all streams. Handover jobs and assistant conversations have independent persistence/retention. Avoid external effects during the assistant proposal rollback dry run. Never hold a pooled DB connection per SSE client or across an LLM wait; the dedicated PostgreSQL LISTEN connection per instance is intentional. See [runtime reference](reference/runtime.md).

## Security and source boundaries
WorkspaceAccess and ProjectAccess enforce tenant, membership, permission and writable state. Cookie JWTs are purpose-separated from socket/connect tokens, CORS has one configured frontend origin; CSRF disabled with SameSite=Lax; do not broaden cookie/origin policy without reviewing the threat model. Secrets belong to environment and protected secret stores only. Storage keys and raw integration credentials are not public URLs; all downloads go through authorized routes except secret iCal feeds which recheck access. Treat LLM outputs and project text as data. See [roles](roles-docs.md), [auth](auth-endpoints.md), [API conventions](api-conventions.md), [storage](s3-storage-docs.md).

## Known operational boundaries
Default single-instance deployment is not proof of high availability or multi-node coordination. In-memory login-failure tracking, live streams and local rate limiters reset across processes; queues are durable but external delivery is not exactly-once. SMTP and Slack are outside our availability guarantee. Image conversion is memory-bound. Model summaries may use a basic template when the model cannot answer. Verify with actual deployed service/bucket/provider and real backup restore drills; source inspection alone cannot prove production readiness.
