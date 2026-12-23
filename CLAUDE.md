# Backend development guidance

Read [docs/README.md](docs/README.md) and the relevant feature guide before changing code. The archived prior guidance is [docs/archive/CLAUDE.md](docs/archive/CLAUDE.md); historical section numbers and timeline notes are not current contracts. This is Java 17 / Spring Boot 4.1.1, PostgreSQL 16, Maven, Spring Security 7. The frontend is separate: do not add frontend code here.

## Commands and environment
- Local startup: bash ./mvnw spring-boot:run with [required environment](docs/development.md), never production credentials.
- Verification: bash ./mvnw -B clean verify with Docker, or -Dtest=Class#method test (Windows: mvnw.cmd).
- Flyway always builds schema; Hibernate validates. Add a new sequential migration for schema/enums and never edit a deployed migration. Check main before assigning versions (V42 at documented baseline).
- .env is not loaded automatically. Missing/blank env values are different. Test profile uses a disposable PostgreSQL container; no production DB.
- [Deployment/CD](docs/deployment.md) is backend only; no secrets, never down -v.

## Non-negotiable implementation rules
- Group code by existing feature and subfolder. Controller = validation/binding, service = rules/transaction/access, repo = scoped queries. Reuse existing classes/calculators. Add DTOs rather than exposing entities. Jackson 3 uses tools.jackson.databind, annotations are com.fasterxml.jackson.annotation; use nullable wrappers in request records.
- All authorization through WorkspaceAccess/ProjectAccess plus documented actual membership/ownership checks. Workspace admin supplement lacks VIEW_WORK. Use requireWritable for domain mutations; restore/reopen/lifecycle and personal read state use their specific gates. Check project-bound IDs even when services accept bare IDs. Do not rely on UI checks or global role claims. Maintain membership cleanup and last-admin/PM locks.
- Project row lock serializes lifecycle, rank, sprint and allocation writes; time log takes project then workspace/user advisory lock; retro mutations lock retro then project; proposal apply locks project then proposal, conversation deletion project/conversation/proposals. Preserve native soft-delete filters and exact same calculator across reports/rules.
- Domain history/audit and durable message/file/email queues belong inside the mutation transaction. Live delivery after commit; external network calls in workers. Never log JWTs, webhook URLs, OAuth codes, private prompts, storage credentials or user-private data. Do not hold DB connections over SSE or LLM waits. S3/local bytes through AttachmentStorage.
- Chat (V42): permanent General, readonly archive, channel-scoped STOMP, per-member cursor, live membership checks, legacy General-only API. Use shared rich-text/mention parser. Project work stream and notification SSE are distinct.
- Slack V35–37 outbound outboxes, encrypted key stable, project-file upload/deletion transaction hooks only. GitHub inbox V31/V34 and calendar token scope; no raw credential logging.
- Assistant V38–41: pure insight rules/versions, stable dismissal keys; workload facts gated first. Use AgentService/registered caller-scoped tools and shared report calculators. ProposalAction calls existing service; preview rolls back, apply checks expected facts and authorization, validates DTOs and typed destructive confirmations, marks real apply via ChangeSource. Do not move real apply to another thread. Read-only projects offer only eligible reopen proposal; no arbitrary writes.
- Swagger @Operation per endpoint, @Tag from OpenApiConfig; explicit success status annotations and binary media. Update matching developer guide and source-derived reference when changing routes, DTOs, config, behavior or migrations.
- For any change write relevant cross-tenant/permission, lifecycle, validation and rollback tests; run full clean verify before PR. No unsupported test claims.

See [architecture](docs/architecture.md), [API conventions](docs/api-conventions.md), [roles](docs/roles-docs.md), [tests](docs/integration-tests.md), [source and test navigation](docs/reference/implementation.md) and [feature documentation](docs/README.md).
