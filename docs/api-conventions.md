# Backend API and development conventions

## 1. HTTP and resource identifiers
REST controllers use /api/v1 with plural lower-case resource names; OAuth browser redirects, STOMP and framework Swagger routes are separate. Use the actual path and HTTP method from the [REST catalog](reference/README.md), including exact parameter names and conditional mappings. IDs are server-generated numeric identifiers in most resources; jobs, AI proposals and conversations may use UUIDs. A key, slug, UUID or token-like resource ID is not a substitute for authorization.

Typical success: 200 for reads/updates, 201 for creates, 202 for queued/accepted work, 204 for no body. Some endpoints intentionally return 200 with a domain result (e.g. proposal FAILED). Inspect each controller before assuming a status. Auth and downloads have special cookie/header behavior. Binary responses can return JSON errors—check status and media type first.

## 2. DTOs and paging
Use request/response DTOs, camelCase fields, ISO timestamps (Instant) and ISO calendar dates (LocalDate); dates without times are not UTC instants. Jackson 3 uses tools.jackson.databind; Jackson annotations remain com.fasterxml.jackson.annotation. Request primitives cannot express omitted/null values: use wrapper types and default/validate in constructors. Validate at the controller with @Valid; when calling services from tools or internal code, validate the same DTO manually. PATCH request fields and explicit clear flags are operation-specific. Never expose database entities or secrets.

Pageable uses zero-based page, size default 20 and maximum 100; generic sort is removed by Pageables.withoutSort on standard lists. Endpoint-specific order/filter fields define order. Return the existing PageResponse, not arbitrary Spring Page serialization. API and DTO catalogs link the exact declarations. Swagger UI at /swagger-ui.html and JSON /v3/api-docs in development; disabled in production. Log in using the auth endpoint in Swagger (same-origin cookie), not a bearer header. New handlers need @Operation and @Tag from OpenApiConfig; declare explicit 201/202 for ResponseEntity and binary content where relevant. OpenApiDocsIntegrationTest validates docs wiring.

## 3. Input validation, confirmation and transactions
Services enforce tenant ownership, permissions and lifecycle, not UI controls. Use the existing service and calculators for imports, integration workers and assistant proposals. Reject malformed or cross-project identifiers before write. Use existing row/advisory locks for concurrency and database constraints as a backstop. Explicit domain confirmations are server-validated 409 responses; inspect details and ask the user before retry, preserving flags already confirmed. Do not retry blindly or introduce an alternate write path. Publish events transactionally and deliver after commit.

## 4. Standard error responses
Example JSON (validation):
~~~json
{
  "timestamp": "2026-12-21T12:00:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed.",
  "path": "/api/v1/projects",
  "fieldErrors": {"name": "must not be blank"}
}
~~~
The envelope has timestamp, status, code, message, path; fieldErrors, cyclePath, openBlockers and conflicts appear when applicable. [ErrorResponse](../src/main/java/team/sprintory_backend/exceptionHandler/ErrorResponse.java), [ExceptionHandler](../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java) and the [error catalog](reference/errors.md) define the actual mappings. Use stable codes, not translated text for program logic. Status categories include 400 invalid input, 401 missing/failed authentication, 403 forbidden, 404 missing/invisible, 409 conflict/confirmation, 413 too large, 429 rate/budget, 500 unexpected, 503 unavailable. Do not disclose nested exception data or secrets. STOMP errors use the same shape and are sent to the sending session's error queue.

## 5. Private projects and authentication
Cookie authentication, credentialed CORS from exactly FRONTEND_URL, SameSite=Lax, Secure in production. For public invitation lookup/webhook/iCal, the purpose-specific access checks still apply. Workspace admins may manage projects outside membership but do not inherit VIEW_WORK; some sensitive features deliberately require actual membership and return 404. See [roles](roles-docs.md) and [authentication](auth-endpoints.md).

## 6. Changes and PRs
Use a clean branch from latest main, feature/fix/docs-oriented prefix and related ticket, separate backend/frontend PRs. Update affected canonical docs in the same PR; record migration and test changes. Never edit a deployed migration. Run clean verify before review; keep production secrets out of screenshots, logs and commits. No formatter/linter plugin configured; readable code and small focused changes remain required.
