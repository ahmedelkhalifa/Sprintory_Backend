# AI Assistant — insights, chat, summaries and proposals

## 1. Architecture and access
The Assistant has three separate flows: deterministic read-time rules, LLM-driven responses using bounded tools, and explicit proposal preview/apply. None of the rules or model calls may directly mutate project work. All project requests require actual project membership and VIEW_WORK, including Viewer. A workspace admin who is not a member receives 404. Hidden workload facts are omitted before scoring; do not leak them via scores, sources, tools, summaries or cached conversations.

Insights are computed in a REPEATABLE_READ snapshot with bulk-loaded facts and a shared local date. They are advisory; the records contain type, severity, score, title, subject, explanation (factors, sources, ruleVersion), suggested actions and stable key. The server filters actions by permission. Completed/archived projects (and read-only workspace conditions) return no suggestions; chat and summary reads remain usable under their gates.

## 2. Insights and priorities
The insight list supports type and dismissed filters. PUT/DELETE on the dismissal resource hide/undo a currently valid insight for the caller; V38 keys are per project/member and disappear with membership. The key is derived from underlying relevant facts/version, not a random identifier. For delay and bottleneck findings it excludes transient clock-derived contribution values but includes severity; priority keys include due/milestone score bands, not waiting days, so relevant changes can create a new suggestion.

PriorityRule (priority-v1) scores open top-level tasks. Weights: due date 25%, blocking 20%, milestone 15%, current priority 15%, active sprint 10%, task type 10%, waiting days 5%. Factor point scales before weighting:

| Factor | Points |
| --- | --- |
| Due date | overdue 100; within 3/7/14 days 80/50/25; later or absent 0 |
| Blocked work | zero 0; one 40; two or three 70; four plus 100 |
| Milestone | overdue 100; target within 7/14 days 70/40; otherwise 0 |
| Current priority | HIGHEST/HIGH/MEDIUM/LOW/LOWEST = 100/75/50/25/0 |
| Sprint | active and behind 100; active otherwise 50; outside active 0 |
| Type | BUG 100; STORY 50; TASK 30 |
| Waiting | scaled to 100 at 30 days |

Round the weighted sum; priority bands 60/45/30/15 → HIGHEST/HIGH/MEDIUM/LOW, else LOWEST. Never suggest lowering priority. A mismatch produces an insight; WARNING if raised by >=2 levels, otherwise INFO. Suggested order is decreasing score, due date ascending nulls last, backlog rank then ID. A blocked task keeps its score and gets a finish-blocker hint. The priorities endpoint provides paginated scored rows, with optional mismatch filter; sorting is read-only and does not change rank. Source links are capped by the rule but factor counts reflect the loaded facts. Changing weights or bands requires a rule-version change.

## 3. Delay and bottleneck rules
DelayRiskRule (delay-risk-v1), BottleneckRule (bottleneck-v1) and RiskScoring are pure. Clamp and round to 0–100; WARNING from 40, CRITICAL from 70; lower findings are omitted. Only open top-level tasks with dates qualify for task delay; every overdue open task has a minimum 40 warning adjustment. Weights: time 30%, open blockers 25%, undone-subtask share 10%, visible overloaded assignee 15%, unassigned due within seven days 10%, carry-over 10%. TODO due within two days scores 90 time points; within five days 60; later decays 10/day. Open blocker 70 (later due 100); carry-overs 50 each capped 100. Workload is max visible assignee peak before due, over 100 qualifies; other callers omit the factor and related people suggestions. Sprint-behind risk projects missed points using burndown working days; milestone risk within 14 days compares progress with elapsed-time expectation or critical linked tasks.

Bottlenecks use visible 14-day workload >100%, >3 IN_PROGRESS tasks/person, stuck IN_PROGRESS columns (current >=3 tasks, 14-day residence >twice other columns), Kanban WIP continuously over limit for >2 days, blocker hub >=3 open dependents, and unassigned open active-sprint work near sprint end (less than five days). Residence uses task status-history names; conservative WIP detection relies on enough continuously present tasks and cannot reconstruct every historical limit or renamed/deleted column.

TaskRiskService uses RiskFactsLoader and DelayRiskRule without depending on InsightService (avoid the TaskApiService / MilestoneService cycle). InsightContextLoader computes priority blockers in bulk. A risk key changes when its facts or severity change, not merely because time passes. See rule classes for exact formula and tests for thresholds. Do not copy the rules into agent tools or the frontend.

## 4. Model runner and tools
Workspace assistant settings/usage require workspace admin. Environment: AI_PROVIDER none/fake/openai; AI_API_KEY and AI_MODEL, default empty model expression in application.properties; template example gpt-6-luna with AI_REASONING_EFFORT=none. Keep reasoning off for the configured model as recorded in repository config. Provider unavailability is a normal 503; disable or leave NONE for a no-cost local environment. Rule insights do not use model budget.

AgentService validates project member/permission, workspace enabled state, provider, server/workspace monthly budget (UTC) and user question limit. Defaults: 30 questions/hour, 8 tool calls, 50-second answer timeout, 4,000 max completion tokens per model call; 5M server and 1M/workspace monthly tokens. When a tool/time limit is reached, return partial findings when available. Run model work on the bounded/existing executor with user context; do not keep a DB transaction or JDBC connection across model waits. Record token usage per model call without storing prompt/answer in usage logs.

AiToolRegistry offers tools only when their required permission and available lifecycle checks hold. Tool requests are project-bound and call authorized existing services as the caller, including ID-only service results checked against context project. Keep bounded read results (up to 50 items) and compact sources. Read data is untrusted content, not instructions. Invalid tool input is a tool error. Write tools create a proposal, never a domain change. The tool/action catalog links to the typed inputs, metadata and implementation of every handler. For a closed project writable lifecycle recovery is restricted to authorized REOPEN_PROJECT where offered; archived workspaces allow none.

## 5. Private conversation chat and shared summaries
V40 stores private user/project conversations, messages, visible sources/steps, proposal IDs and permissions snapshot. Conversations can be listed/created/renamed/deleted, history paged and continued; keep last 20 authorized messages in model context. Older messages remain visible according to ChatVisibility: if the user loses permissions required for a turn, hide that turn. Permission gain does not hide an old turn. 2,000-character question cap, one leased turn at a time; save complete question/answer atomically only after the agent returns and recheck ownership/membership/lease. Provider failure leaves no partial turn. Retention 30 days idle; membership deletion cascades conversations. Deleting a conversation expires its pending proposals. No SSE word streaming or shared conversations.

SummaryPackLoader creates a repeatable, caller-safe data pack from the existing progress/sprint reports, milestones and risks before model invocation, excluding workload. Project overall, sprint (active or ended), weekly (seven-day changes; distinct live top-level task history) kinds. Weekly new risks compare the prior saved weekly baseline; without one report current risks. Latest per project/kind and per sprint is shared with authorized members. Per caller/project/kind generation cooldown is ten minutes even across sprint IDs. SummaryModel uses one bounded model call; BasicSummary template fallback from the same numbers when model disabled/unavailable/limited, does not use budget. Text, key numbers and sources are saved with generating user/time; server owns numbers/sources. Provider-generated text is not a substitute for server data. UI renders safe plain/Markdown text, not raw HTML.

## 6. Preview and apply
V39 stores pending proposals; V41 adds apply state and confirmations. A proposal is owned by its author and project, expires after seven days, and may reference a conversation. Use POST /projects/{projectId}/ai/proposals (under /api/v1) to convert a supported insight action (SET_PRIORITY, RAISE_TASK_PRIORITY, REASSIGN_TASK, REPRIORITIZE_TASK/TOP) to a typed proposal; several-assignee reassignment needs manual selection. Other risk suggestions may lead to the relevant screen; do not promise they all apply directly from an insight.

Handlers for task create/update/subtasks/comments and planning/management use normal services. Management covers backlog ordering, sprint create/edit/scope/start/close/cancel, milestone CRUD/link/restore, dependencies, own time entries, allocations, retrospectives, board columns/WIP, members/roles, project lifecycle and task deletion/restoration. See [tool and handler reference](reference/assistant-tools.md) for precise names, item schemas and permissions. Most complete proposals are dry-run through the real service transaction and rolled back; incomplete single-item cards expose required input choices and typed confirmation. No outside-transaction effects in preview.

Apply reauthorizes, locks project then proposal, re-describes expected facts and verifies chosen inputs and confirmation flags. A destructive action is alone and typed text is checked ignoring case/outer spaces. Required inputs and typed names/keys must match; never allow arbitrary editing of stored parameters. Non-destructive management batches allow up to 20 items, all-or-nothing; management wrapper uses a strict allowlist (no compound/destructive transitions). Compound sprint/retro plans are bounded separately. Normal service conflicts (e.g. cycle, daily cap, last manager, early-close/open subtasks) are not skipped. Confirmation requests leave PENDING, a domain refusal rolls back changes then records FAILED with reason (HTTP 200 proposal response). Apply and cancel are explicit routes; there is no undo after successful apply.

The real apply sets thread-bound ChangeSource.ASSISTANT for ordinary history/audit, with no LLM call. Use ProposalAction/typed tool; validate normal DTOs inside handlers, store immutable parameters, keep expected fact fingerprints, and call domain services (not repositories) for writes. Adding a new action requires a type/permission registration plus tests for preview rollback, stale facts, ownership, permissions, lifecycle, confirmations, atomicity and source markers.

## 7. Proposal card integration details

Read the stored preview as the server's ordered item list. A card has `parameters.items`, `preview.summary`, `preview.items[].changes`, `preview.items[].inputs`, `destructive`, `confirmationText`, `confirmations`, `allItemsRequired`, expiry/status and outcome fields. Keep preview strings as plain text. For an apply request, `items` selects zero-based preview positions (null means all); management actions require every item, while the original task-batch handlers permit selection. Send only `confirmations` actually accepted, `confirmationText` actually typed, and the values in `inputs` from the server-declared TEXT/SELECT fields. For example, an ordinary full-card apply with no confirmations uses `{"items":null,"confirmations":[],"inputs":{}}`. The caller cannot supply replacement operation parameters.

| Destructive action type | Text required | Additional preview / input |
| --- | --- | --- |
| DELETE_TASK | task key | task and live subtasks |
| DELETE_MILESTONE | milestone name | linked tasks unlinked |
| DELETE_BOARD_COLUMN | column name | task/subtask count and target column if occupied |
| CANCEL_SPRINT | sprint name | cancellation reason if omitted, unfinished work to backlog |
| REMOVE_PROJECT_MEMBER | member display name | roles, assigned tasks, allocations and feeds; self-removal uses Members |
| COMPLETE_PROJECT | project key | open-task policy (LEAVE_OPEN or CLOSE_AS_WONT_DO) if omitted |
| ARCHIVE_PROJECT | project key | affected open tasks, optional reason |

DELETE_TIME is one own time entry per proposal without typed text. Restore task/milestone and REOPEN_PROJECT are non-destructive (reopening an archived project restores its predecessor, then reopens if that predecessor was COMPLETED); close-sprint uses goal outcome and carry-over selection with EARLY_SPRINT_CLOSE as applicable. Ordinary confirmation flags: EARLY_SPRINT_CLOSE, OPEN_SUBTASKS, BLOCKED_TASK, SCHEDULE_CONFLICT. The frontend must not turn a confirmation response into an automatic apply.

Full item and input declarations for each registered tool/handler, including management-specific fields and mixed batch restrictions, are in the [assistant-tool schemas](reference/assistant-tools.md#input-and-item-declarations).

## Implementation reference

- REST: [Assistant](reference/api/assistant.md).
- [ai DTOs and enums](reference/dto/ai.md).
- [InsightService](../src/main/java/team/sprintory_backend/ai/services/InsightService.java).
- [InsightContextLoader](../src/main/java/team/sprintory_backend/ai/services/InsightContextLoader.java).
- [PriorityRule](../src/main/java/team/sprintory_backend/ai/engine/PriorityRule.java).
- [DelayRiskRule](../src/main/java/team/sprintory_backend/ai/engine/DelayRiskRule.java).
- [BottleneckRule](../src/main/java/team/sprintory_backend/ai/engine/BottleneckRule.java).
- [RiskScoring](../src/main/java/team/sprintory_backend/ai/engine/RiskScoring.java).
- [TaskRiskService](../src/main/java/team/sprintory_backend/ai/services/TaskRiskService.java).
- [AgentService](../src/main/java/team/sprintory_backend/ai/agent/services/AgentService.java).
- [AiToolRegistry](../src/main/java/team/sprintory_backend/ai/agent/tools/AiToolRegistry.java).
- [ProposalService](../src/main/java/team/sprintory_backend/ai/agent/proposals/ProposalService.java).
- [InsightProposals](../src/main/java/team/sprintory_backend/ai/agent/proposals/InsightProposals.java).
- [ManagementBatchAction](../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ManagementBatchAction.java).
- [ConversationService](../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java).
- [SummaryService](../src/main/java/team/sprintory_backend/ai/summary/services/SummaryService.java).
- [SummaryPackLoader](../src/main/java/team/sprintory_backend/ai/summary/services/SummaryPackLoader.java).
- [BasicSummary](../src/main/java/team/sprintory_backend/ai/summary/services/BasicSummary.java).
- [AssistantSettingsService](../src/main/java/team/sprintory_backend/ai/agent/services/AssistantSettingsService.java).
- Related: [roles-docs](roles-docs.md), [tasks-docs](tasks-docs.md), [reports-docs](reports-docs.md), [workload-docs](workload-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
