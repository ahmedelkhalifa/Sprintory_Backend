# Sprintory — AI Assistant API contract (R32–R37)

**Status:** Shared contract; backend foundation implemented, production rules and frontend shell separate.
**Scope of the foundation story:** shared insight model, rule interface, insight list and personal dismissals, Overview Assistant card, Assistant page shell and shared Why? panel. This backend PR does not implement the frontend. The actual rules, agent/tools, chat and proposal execution belong to later stories.
**Related:** [Requirements](./requirements.md) R32–R37, [API conventions](./api-conventions.md), [Roles](./roles-docs.md), [Tasks](./tasks-docs.md), [Dependencies](./dependencies-docs.md), [Schedule](./schedule-docs.md), [Workload](./workload-docs.md), [Burndown](./burndown-docs.md), [Milestones](./milestones-docs.md), [Audit log](./audit-log-docs.md).

This is the shared contract for all Assistant work. Change the contract and code in the same PR when an interface changes. The later-story sections define integration interfaces, not implemented endpoints or new permissions. All examples are illustrative fixtures, not production rules or scoring thresholds.

## 1. Behaviour and access

The Assistant is advisory. It identifies priorities, delay risks and bottlenecks and explains them using project data. It does not modify project work, send notifications, run an LLM or execute actions in this foundation story. Both Scrum and Kanban are supported; sprint-specific rules only run where applicable.

| Caller/state | Insights and personal dismissals | Workload-based insights |
| --- | --- | --- |
| PM, PO, SM with project membership | Allowed with `VIEW_WORK` | Allowed with `ALLOCATION_VIEW_ALL` |
| Other project member (including Viewer) | Allowed with `VIEW_WORK` | Not returned |
| Workspace Admin without project membership | 404 | Not returned |
| Other non-member / missing project | 404 | Not returned |
| Unauthenticated | 401 | Not returned |
| COMPLETED or ARCHIVED project | Empty list; no new dismissals | Not returned |
| Active project in archived workspace | Read-only insights; no mutation suggestions | Same permission as above |

Use `ProjectAccess` and existing permissions, not hard-coded role checks. This story explicitly requires actual project membership; check it even for workspace admins, who otherwise have some management permissions without membership. A member missing `VIEW_WORK` gets 403. The workload restriction covers the insight itself, factors, sources, actions and later chat tool results. Never include hidden workload information in a general insight. Do not name other projects or expose their individual allocation data.

No new permission. A dismissal is a personal preference, not an edit of project work; Viewers may dismiss and undo. For consistency, dismissal writes in a read-only project/workspace return 409 (including undo); reopening restores access to existing dismissals. Existing dismissals are not erased just because a project is completed or archived.

## 2. Shared JSON models

### 2.1 Insight

```json
{
  "key": "DELAY_RISK:TASK:42:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
  "type": "DELAY_RISK",
  "severity": "WARNING",
  "score": 70,
  "title": "MOB-42 may miss its due date",
  "subject": { "type": "TASK", "id": 42, "label": "MOB-42 Login page" },
  "explanation": {
    "factors": [
      { "label": "Open blockers", "value": 2, "weight": 0.6, "contribution": 60 },
      { "label": "Days until due", "value": 1, "weight": 0.4, "contribution": 10 }
    ],
    "sources": [
      { "type": "TASK", "id": 42, "label": "MOB-42 Login page", "link": "/workspaces/7/projects/12/tasks/42" },
      { "type": "TASK", "id": 41, "label": "MOB-41 Authentication API", "link": "/workspaces/7/projects/12/tasks/41" }
    ],
    "ruleVersion": "delay-risk-v1"
  },
  "suggestedActions": [
    { "label": "Review due date", "type": "RESCHEDULE_TASK", "parameters": { "taskId": 42 }, "requiredPermission": "EDIT_TASKS" }
  ],
  "dismissed": false
}
```

The sample score and hash are mock data. The rule story defines real factor values, score calculations, severity and facts.

| Field | Contract |
| --- | --- |
| `key` | Opaque stable identifier; string, max 128 characters; never client-generated |
| `type` | `PRIORITY`, `DELAY_RISK`, `BOTTLENECK` |
| `severity` | `INFO`, `WARNING`, `CRITICAL` |
| `score` | Integer 0–100 inclusive; higher means stronger priority/risk/bottleneck within the rule's semantics, not a probability |
| `title` | Non-empty plain text |
| `subject` | `{type, id, label}`; type `TASK`, `PERSON`, `SPRINT`, `COLUMN`; numeric positive ID; label plain text |
| `explanation` | Non-null object (§2.3) |
| `suggestedActions` | Array, possibly empty; permission-filtered (§2.4) |
| `dismissed` | Boolean for current caller and exact key; response metadata only |

All arrays are present even when empty; no null arrays. The model is shared by rules and the API; user-specific metadata and action filtering belong to the service, not rules. Rule implementations must supply meaningful factors, sources and rule version.

### 2.2 Stable key and fact fingerprints

Format: `<type>:<subjectType>:<subjectId>:<sha256>` (lowercase 64-character hexadecimal SHA-256). Hash a canonical UTF-8 representation of the rule identity/version and the normalized facts actually used in that result. Include project identity if needed for an unambiguous rule input. Use deterministic field ordering, sorted unordered collections, consistent numbers and ISO dates; never hash iteration order, localized labels, current timestamp, random IDs, caller permissions or dismissal state. Include the server date only when it is a material fact (e.g. remaining days). The key does not change merely because someone opens the page. Changes to relevant facts or scoring rule version produce a new key; unrelated edits do not. A rule author defines exactly which facts participate. If facts revert to an identical fingerprint, the earlier dismissal applies again.

The service must return at most one insight per key. Different rules producing the same type/subject must have distinct rule identities in the fingerprint. Clients use the key unchanged for rendering and dismissal; they do not parse it or infer its meaning.

### 2.3 Explanation and shared sources

`factors` is an ordered array of `{label, value, weight, contribution}`. `label` is plain text; `value` is a JSON scalar (number, string or boolean); `weight` is a finite non-negative number in the rule's documented units; `contribution` is a finite signed number in score points. The factors show the actual calculation, not invented justifications. Rule authors document normalization, baseline, rounding, caps and interactions so the score can be reconstructed; where applicable the score is the bounded, rounded sum of contributions. Do not assume all rules have identical weights. The UI displays returned values, not a recomputed score.

`sources` is an ordered array of `{type, id, label, link}`. `type` is a resource kind (initial shared vocabulary: `TASK`, `PERSON`, `SPRINT`, `COLUMN`, `PROJECT`, `MILESTONE`, `DEPENDENCY`, `WORKLOAD`, `REPORT`); `id` is the positive numeric ID of the referenced entity or, for aggregate views, its owning project/person/sprint as documented by the producer. `label` names the actual evidence. `link` is a safe same-origin application path to an existing view, not an API URL, external URL or download token. Use existing task/project route builders and valid workspace routing; for aggregate data link to its owning view. Sources must remain within the caller's permitted data. Deduplicate identical sources while preserving meaningful order. Every link still requires normal authorization when opened.

`ruleVersion` is a stable non-empty machine-readable identifier such as `delay-risk-v1`. Bump it for changes to facts, scoring or interpretation that invalidate previous dismissals. The Why? panel renders the supplied version. Chat answers reuse the exact source object, with no rule version required for ordinary chat text.

### 2.4 Suggested action

```json
{
  "label": "Review assignment",
  "type": "REASSIGN_TASK",
  "parameters": { "taskId": 42 },
  "requiredPermission": "EDIT_TASKS"
}
```

`label` is plain text; `type` is a registered action identifier; `parameters` is a typed JSON object specific to the action; `requiredPermission` is an existing `ProjectPermission` enum value (not a role or newly invented permission). Examples of future action types: `REASSIGN_TASK`, `RESCHEDULE_TASK`, `REPRIORITIZE_TASK` (`MANAGE_BACKLOG`). The proposals story finalizes supported types and validates their complete parameters. A suggestion may name a task without choosing new values; it is not an executable command. Unknown or unauthorized actions are omitted by the server. Include only actions the current user can perform under the existing project, permission and lifecycle rules, including additional action-specific checks. Do not expose hidden target data through parameters. No arbitrary URLs, SQL, tool calls or free-form method names as actions. This foundation renders suggestions as advisory text only; no Apply button or mutation endpoint.

## 3. Foundation endpoints

All use existing cookie authentication and the standard `/api/v1` prefix; use the existing authenticated frontend HTTP client. No caller/user ID accepted in requests.

| Method | Path | Success | Permission |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/ai/insights` | 200 + `InsightListResponse` | membership + `VIEW_WORK` |
| PUT | `/api/v1/projects/{projectId}/ai/insights/{key}/dismissal` | 204 | membership + `VIEW_WORK` |
| DELETE | `/api/v1/projects/{projectId}/ai/insights/{key}/dismissal` | 204 | membership + `VIEW_WORK` |

### 3.1 List insights

`GET /api/v1/projects/12/ai/insights?type=DELAY_RISK&dismissed=false`

| Query | Meaning |
| --- | --- |
| `type` | Optional single enum from §2.1; omit for all types |
| `dismissed` | Optional boolean, default `false`: only undismissed. `true`: only currently dismissed insights (for Show dismissed) |

Invalid enum or boolean returns 400. Response:

```json
{
  "insights": [],
  "today": "2026-12-17"
}
```

With rules registered, `insights` contains objects from §2.1. `today` is the server date used by every rule in this request (same date convention as existing calculators). Sort by severity `CRITICAL`, `WARNING`, `INFO`, then score descending, then key ascending as a deterministic tie-breaker. Filter by type and dismissal before returning. No pagination in foundation; later rule stories should bound their candidate sets and document any limits, not silently drop results in the service. The Overview uses the first three undismissed insights in server order. No rules are registered in production until later stories: an empty array is a successful response, not an error. Completed/archived projects return the same empty shape for either dismissal filter, after authorization.

### 3.2 Dismiss and undo

`PUT /api/v1/projects/12/ai/insights/{key}/dismissal` (no body). URL-encode the key as one path segment. The server verifies the key is a currently computed, visible insight for the caller/project (including already-dismissed ones). Return 204 for a successful or repeated dismissal; return 404 for a well-formed but stale, unknown or inaccessible insight. Never accept arbitrary keys into storage.

`DELETE /api/v1/projects/12/ai/insights/{key}/dismissal` (no body). Delete only the caller's dismissal for the given project/key. Return 204 even if already absent, including a stale key; it must not delete a different user's dismissal. Invalid key syntax/length returns 400. Authorization is checked first for both operations. Use the same read-only checks as other project writes. No audit entry or project history event for either operation.

When facts change, a new key appears automatically; an old dismissal does not suppress it. The dismissed view shows only current insights with a matching dismissal, not historical snapshots. Old dismissal rows may remain until membership cleanup; no retention job in this story.

### 3.3 Errors

Use [API conventions](./api-conventions.md) §4 and the existing error envelope (`timestamp`, `status`, `code`, `message`, `path`, optional `fieldErrors`). No AI-specific error enum is required in the foundation.

| HTTP | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` / `VALIDATION_ERROR` | Invalid filter, key or input |
| 401 | `AUTHENTICATION_ERROR` | Not authenticated |
| 403 | `ACCESS_DENIED` | Member without required permission |
| 404 | `RESOURCE_NOT_FOUND` | Missing/inaccessible project; unknown visible insight for dismiss |
| 409 | `CONFLICT` | Read-only project/workspace for dismissal writes (existing lifecycle error format) |
| 500 | Existing generic server error | Calculation failed; no fabricated insights or misleading empty success |

## 4. Backend structure and computation

New `team.sprintory_backend.ai` package, following other features:

```text
ai/
  models/       InsightType, InsightSeverity, subject, explanation, source,
                factor, suggested action, dismissal entity
  dto/          InsightResponse, InsightListResponse (and later chat/proposal DTOs)
  engine/       InsightRule, InsightContext, stable key helper
  repositories/ InsightDismissalRepository
  services/     InsightService, context loading and dismissal service
  controllers/  InsightController
```

Shared Java interface (foundation, no concrete production rule):

```java
public interface InsightRule {
    String version();
    List<Insight> evaluate(InsightContext context);
}
```

`InsightContext` is immutable and contains the project identity, template, server `LocalDate today`, and permitted fact snapshots required by registered rules. No JPA lazy entities, repositories, authenticated principal, HTTP clients or service calls inside rules. Context field groups are added alongside later rules with the corresponding tests. Pass date through context; no direct system clock calls in rules. Version uniquely identifies the rule and scoring revision. Rules are pure classes tested by plain JUnit without Spring or a database. The production registry may be empty; a test rule demonstrates the full API.

`InsightService` opens a single `@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)` transaction for the list. Access check, fact loading, existing calculator calls, rule execution, permission filtering and dismissal lookup all use that snapshot. Reuse the existing burndown, workload, schedule-conflict, dependency and milestone calculations; do not implement parallel business definitions. Load only permitted data, in bounded batches; do not issue one query per insight. No independent `REQUIRES_NEW` reads or external network calls in this snapshot. A rule requiring workload data does not execute without `ALLOCATION_VIEW_ALL`. Context loading must not retrieve restricted facts for unauthorized users. Use deterministic evaluation; no persisted insight results or shared cross-user cache. A dismissal PUT re-evaluates visibility and the current key within its write transaction.

The insight and explanation model and `InsightRule` interface should be the first backend commit/mergeable change, allowing later rule developers to work against the same types. Register the Assistant Swagger group in `OpenApiConfig`, use `@Tag(name = "Assistant")`, and add one-line `@Operation` summaries to every implemented endpoint.

### 4.1 Dismissal persistence

One Flyway migration: V38, pending confirmation of the merge order with Slack V35–V37. Do not deploy V38 before lower pending migrations.

`ai_insight_dismissals`: `user_id`, `project_id`, `insight_key` (varchar 128), `dismissed_at` (timestamp with time zone). Composite primary key or unique constraint on `(user_id, project_id, insight_key)`; a composite foreign key to `project_members(project_id, user_id)` with deletion cascade (which also covers user/project deletion); index for project/member cleanup if not covered by the chosen key order. Use server timestamp and idempotent insert with database uniqueness protection. Do not persist insight JSON or rule facts.

All existing paths that remove project/workspace membership delete affected dismissals in the same transaction through the composite membership foreign key, including team-based removal if an actual project membership is deleted. No separate cleanup call is necessary. A removed member later rejoining does not inherit old dismissals. Workspace removal cleans up all projects in that workspace, not other workspaces. Retaining another valid membership path does not count as leaving. Ensure membership removal and dismissal insertion are serialized using existing membership locking or equivalent constraint/transaction protection so no orphan preference survives a concurrent removal.

## 5. Frontend foundation

- Overview **Assistant** card: fetch undismissed insights, display first three in server order (title, severity, score where useful, Why? link), and button **Open Assistant**. Successful empty state: **No issues found.** Loading and failure are distinct from empty; retry errors. Do not show the card to callers without work access.
- Assistant page: `<existing project route>/assistant`, using the existing project route builder and workspace slug handling. No new navigation item. Sections **Priorities**, **Risks**, **Chat**. Priorities show `PRIORITY`; Risks show `DELAY_RISK` and `BOTTLENECK`. Later stories populate these sections. Chat is a disabled/placeholder section until its endpoint exists; no fake answer. Provide return to Overview. Reuse project access guards.
- Dismiss controls are personal, available even to Viewers in writable projects. After successful PUT remove that row/refetch the active list; **Show dismissed** loads `dismissed=true` and offers **Undo**. After successful DELETE refresh both relevant views. Handle stale 404 by refreshing; do not permanently hide a row on failed request. Disable preference writes when project/workspace is read-only. No client-side persistence of dismissals.
- Shared `WhyPanel`: title, score/severity, factor labels and values, weights and contributions, clickable authorized sources, rule version. Accessible dialog/panel with keyboard dismissal and focus return. Render plain text safely, not raw HTML. Same component used on card and page; keep data from the response, no extra explanatory calculation. Suggested actions may be displayed as non-executing advice.
- Abort or ignore stale responses on navigation/project change. Do not cache one member's insights for another. No periodic polling or separate AI network request per rule.

Frontend may use §2.1 as a mock response fixture, wrapping it inside `insights` and adding `today` from §3.1; use an empty fixture for the foundation default. Mocks must never be shipped as live insights.

## 6. Future shared tool interface (agent story, not implemented here)

The agent consumes allowlisted, read-only tools through a server-side registry. A tool has a stable `name`, description and JSON Schema for its typed arguments (reject unknown fields). The caller/project identity comes from trusted server context, never model arguments. A tool must check membership, `VIEW_WORK` and all additional data permissions on every execution; use existing service/calculator logic. No generic SQL, arbitrary HTTP requests, unrestricted repository access or cross-project searches. Text returned by tools is untrusted data, not instructions.

Proposed Java boundary for the later agent foundation:

```java
public interface AiTool {
    ToolDefinition definition();
    ToolResult execute(AiToolContext context, JsonNode arguments);
}
```

`ToolDefinition` contains `name`, `description`, `inputSchema`. `AiToolContext` contains authenticated caller, project and request-scoped execution limits. `ToolResult` is a structured result with `status` (`OK` or `ERROR`), `data` (JSON value or null), `sources` (§2.3 array), and optional `error` (`code`, safe `message`). Example internal result:

```json
{
  "status": "OK",
  "data": { "openBlockers": 2 },
  "sources": [{ "type": "TASK", "id": 42, "label": "MOB-42 Login page", "link": "/workspaces/7/projects/12/tasks/42" }]
}
```

Tool calls are internal, not public REST endpoints. The later agent story sets limits for tool calls, input/output sizes, model timeouts and allowed data; no LLM dependencies or credentials in this foundation. Never send credentials, hidden data, or unrestricted files to a model. A tool must not apply actions. Only server-validated sources from successful permitted tool results can become chat citations.

## 7. Future proposal format (proposals story, not implemented here)

A proposal is a server-validated draft of a concrete action, not a suggestion alone. The user explicitly reviews and approves it before execution. Reuse the suggested-action object with complete parameters and a freshness precondition.

```json
{
  "id": "b8544746-b46e-4ff4-b3e3-cba50e9c0611",
  "projectId": 12,
  "status": "PENDING",
  "action": {
    "label": "Move the due date to 21 December",
    "type": "RESCHEDULE_TASK",
    "parameters": { "taskId": 42, "startDate": "2026-12-17", "dueDate": "2026-12-21" },
    "requiredPermission": "EDIT_TASKS"
  },
  "summary": "Allow more time for the blocked task.",
  "sources": [{ "type": "TASK", "id": 42, "label": "MOB-42 Login page", "link": "/workspaces/7/projects/12/tasks/42" }],
  "createdAt": "2026-12-17T09:00:00Z",
  "expiresAt": "2026-12-17T10:00:00Z"
}
```

Proposed status vocabulary: `PENDING`, `APPLIED`, `REJECTED`, `EXPIRED`, `STALE`. UUID assigned by server, scoped to project and requesting user. The proposal service stores authoritative freshness conditions server-side (target versions/relevant facts); never trust client-supplied action data, permissions or model-generated commands. TTL, persistence and exact apply/reject API are finalized in the proposals story. Before execution recheck access, state, target existence, freshness, parameters and all existing business validations, including existing explicit confirmations. Use ordinary domain services so history, audit and other side effects are consistent. Applying must be atomic and idempotent; stale or rejected proposals cannot execute. No proposal table, endpoints or apply buttons in foundation. Suggested actions can exist without a proposal.

## 8. Future chat API (chat story, not implemented here)

Proposed endpoint: `POST /api/v1/projects/{projectId}/ai/chat`, JSON request/response, authenticated member with `VIEW_WORK`. One question per request in the initial interface; no streaming or persisted conversation assumed. Read-only/advisory; no tool may modify work. Completed/archived projects do not run the agent (409). Archived workspaces may be read only subject to the same access rules; no actionable proposals for read-only projects/workspaces.

Request:

```json
{ "message": "Why is the login task at risk?" }
```

Response (`200`):

```json
{
  "answer": "The login task has two open blockers. Review them before changing its due date.",
  "sources": [{ "type": "TASK", "id": 42, "label": "MOB-42 Login page", "link": "/workspaces/7/projects/12/tasks/42" }],
  "proposals": []
}
```

`message` is non-blank plain text; initial proposed max 4,000 characters. `answer` is plain text; sources and proposals are arrays, not null. Proposals stay empty until that feature exists. Source shape is identical to insight explanations. Responses state uncertainty when the available facts are insufficient; do not fabricate citations or present model output as verified calculation. Handle invalid input with 400, auth/access with 401/403/404, state with 409, and unavailable/rate-limited model with appropriate safe 503/429 errors documented by the agent story. Do not expose provider errors, prompts, tokens or other users' requests. Agent/chat stories may extend this contract in their own PR (including conversation IDs, history and streaming if needed), preserving shared source/action shape. No fake chat endpoint or LLM configuration in this PR.

## 9. Acceptance and regression tests

| AC | Verification |
| --- | --- |
| 1 | Contract contains insight, explanation, sources, action, tool, proposal and chat formats; later features marked explicitly |
| 2 | Test-only pure rule returns insight through GET with factors, sources and rule version; empty production registry returns empty list |
| 3 | Forbidden actions removed while visible insight remains; Viewer and restricted workload cases tested |
| 4 | PUT hides exact key for caller only; another member sees it; dismissed filter lists it |
| 5 | Relevant fact change yields new key; identical/unrelated inputs keep key; order-independent canonicalization |
| 6 | DELETE restores visibility; repeat PUT/DELETE idempotent; stale PUT rejected |
| 7 | Non-member and non-member workspace Admin get 404; completed/archived return empty; unauthenticated 401 |
| 8 | Overview top three in server order, correct empty/loading/error states, Assistant link |
| 9 | Shared Why? panel shows factors, sources as links and rule version; keyboard/focus and safe text |

Additional backend checks: permissions and read-only writes, cross-project/user isolation, malformed filters/keys, membership cleanup paths and concurrent removal, real PostgreSQL migration/uniqueness, consistent transaction snapshot, stable sorting, no audit or project mutations, no restricted facts in explanations or actions. Test the empty rule registry and a test rule with plain JUnit. Swagger coverage and full Maven verification required before backend merge. Frontend verifies routing, dismissal/undo, stale responses and build; use mock data until backend is ready.

## 10. Implementation and ownership

Day 1: agree on this contract and merge shared model/`InsightRule` first. Foundation backend implements only §§1–4 and their tests; frontend implements §5. Priorities and risk/bottleneck stories register actual rules, scoring and factual inputs. Agent foundation implements §6; proposals and chat stories implement §§7–8. No LLM provider, concrete scoring formulas or migration version has been chosen in this document.

Contract decisions not explicitly specified in the story (for team review): `/ai/insights` routes, PUT/DELETE dismissal resource, dismissed-only boolean filter, deterministic tie-break, SHA-256 key encoding, read-only dismissal policy, source vocabulary, and proposed synchronous chat/tool/proposal boundaries. These are deliberate defaults to unblock parallel work and can be changed in the contract before implementation. No backend or frontend code has been changed by this document.

## Foundation implementation notes

- `InsightRule.requiresWorkload()` defaults to false; workload rules must override it. The service skips them before evaluation for callers without `ALLOCATION_VIEW_ALL`. Add typed immutable calculator snapshots to `InsightContext` when implementing the first real rules; no production facts are loaded in this foundation.
- `InsightKeys.create(type, subject, projectId, ruleVersion, canonicalFacts)` hashes a length-delimited rule version and canonical facts. The rule author owns canonicalization.
- V38 is reserved pending coordination with Slack V35–V37. The composite membership foreign key cascades dismissal cleanup on every actual membership deletion, including workspace removal, without new service dependencies. Concurrent insertion cannot leave an orphan.
- Suggested actions are advisory; the foundation allowlists the three documented action types with their existing permissions. Later action stories must add target-specific authorization and validation as they register real rules. No action execution exists.
