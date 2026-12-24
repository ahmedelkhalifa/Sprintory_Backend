# AI assistant

## Overview

The assistant helps a team decide what to do next. It looks at the project's own data and offers five things:

| Part | What it does | Uses an AI model |
| --- | --- | --- |
| **Suggested priorities** | Scores every open task and suggests raising a priority that looks too low | No, except for the optional AI order |
| **Risks and bottlenecks** | Warns about likely delays and overloaded people or columns | No |
| **Chat** | Answers questions about the project | Yes |
| **Summaries** | Writes a short progress text | Yes, with a fixed template as a fallback |
| **Proposals** | Prepares changes that a person can review and apply | Only to prepare them, never to apply them |

Two rules hold everywhere:

- **The assistant never changes the project by itself.** Every change is a proposal, and nothing happens until a person clicks Apply.
- **It explains itself.** Every score shows the factors behind it, and every answer links to the data it used.

## Who can do what

| Action | Who |
| --- | --- |
| See priorities and risks, hide a suggestion for yourself | Every project member |
| Chat and create summaries | Every project member |
| See warnings that use other people's workload | Project Manager, Product Owner, Scrum Master |
| Apply a proposal | The person it was made for, if their role allows the change |
| Turn the assistant on or off, set its monthly limit, see its usage | Workspace admin |

A workspace admin who is not a member of the project cannot use its assistant. The assistant always works with the rights of the person asking, so it can neither show nor change anything that person could not see or change themselves. A Viewer can ask questions but never gets proposals.

## How it works

### Suggested priorities

Every open task gets a score from 0 to 100. Subtasks are not scored, because they follow their parent task. The first seven factors each give 0 to 100 points, multiplied by a weight:

| Factor | Weight | Points |
| --- | --- | --- |
| Due date | 25% | Overdue 100; due within 3 days 80, 7 days 50, 14 days 25; otherwise 0 |
| Open tasks it blocks | 20% | One 40; two or three 70; four or more 100 |
| Milestone | 15% | Overdue 100; target within 7 days 70, 14 days 40; otherwise 0 |
| Current priority | 15% | Highest 100; High 75; Medium 50; Low 25; Lowest 0 |
| Sprint | 10% | In the active sprint 50, or 100 if that sprint is behind; otherwise 0 |
| Type | 10% | Bug 100; Story 50; Task 30 |
| Days since created | 5% | Grows evenly to 100 at 30 days |
| Urgency of a task it blocks | – | Lifts the task to the score of the most urgent open task it blocks |

The last factor makes sure that **a blocker is never less urgent than the task waiting for it**.

The score leads to a suggested priority:

| Score | 60–100 | 45–59 | 30–44 | 15–29 | 0–14 |
| --- | --- | --- | --- | --- | --- |
| Suggestion | Highest | High | Medium | Low | Lowest |

The assistant only suggests **raising** a priority. A low score often just means that nobody entered a due date, which is no reason to overrule a person's choice.

**Example.** A Medium bug is due tomorrow, blocks two open tasks, was created 12 days ago and is in an active sprint that is behind. Its score is 20 + 14 + 0 + 7.5 + 10 + 10 + 2 = 63.5, rounded to 64, so the assistant suggests Highest.

**The suggested order** sorts by score. When scores are equal, the task with fewer open blockers comes first, so a blocker always appears before the tasks waiting for it. Then come the due date and the backlog order. The real backlog order does not change.

### The AI order

A score cannot read. The AI order therefore lets the model look at the titles and short descriptions of the first 30 tasks and arrange them for work, with one sentence of reason for each. It can be made for the whole project or only for your own tasks.

- The server keeps known blockers first, whatever the model answers.
- If the model believes that one task needs another and no link exists, it says so as an **assumed blocker**.
- The order is saved and reused until something about those tasks changes, or a new day starts.
- If the model can't be used, the normal score order is returned together with the reason: `AI_OFF`, `UNAVAILABLE`, `BUDGET` or `FAILED`.

### Risks and bottlenecks

These warnings also have a score from 0 to 100. Below 40 nothing is shown, from 40 it is a **warning**, and from 70 it is **critical**.

**A task is likely to be late.** Only open tasks with a due date are checked:

| Factor | Weight |
| --- | --- |
| Little time left | 30% |
| Blocked by an open task, more so if that task is due later | 25% |
| Someone assigned has more than 100% workload | 15% |
| Unfinished subtasks | 10% |
| Nobody assigned and due within 7 days | 10% |
| Carried over from earlier sprints | 10% |

An overdue task always gets at least a warning.

**A sprint or milestone is likely to be late.** A sprint is reported when its burndown is behind. A milestone is reported when its target is at most 14 days away, or already past, and its progress is behind the time that has passed, or when one of its tasks is at critical risk.

**Work is stuck somewhere (a bottleneck):**

- a person has more than 100% workload in the next two weeks
- a person has more than three tasks in progress
- tasks stay more than twice as long in one column as in the other in-progress columns
- a Kanban column has been over its WIP limit for more than two days
- one open task blocks three or more others
- a sprint ends in less than five days and still has unassigned tasks

The workload factors are left out for people who may not see other people's workload.

### Hiding a suggestion

Anyone can dismiss a suggestion for themselves, and undo that later. It stays hidden until the facts behind it change, for example a new due date. Time passing alone does not bring it back.

### Chat

A conversation is private: nobody else can read it, not even a workspace admin. For each question the model receives the last 20 messages, basic facts about the project, and a set of **tools** for reading tasks, sprints, reports and so on. The answer shows which steps the assistant took and which sources it used.

A conversation is deleted after 30 days without new messages, or when the person leaves the project. If a person loses a permission that an older answer relied on, that answer is hidden from them.

### Summaries

There are three kinds: the whole **project**, one **sprint**, and the last seven days (**weekly**). The server calculates the key numbers from the normal reports, and the model only writes the text around them. If the model is not available, a **basic summary** is written from a template with the same numbers.

The latest summary of each kind is shared with every project member. For that reason it never contains workload data or anything from private chats.

### Proposals

```mermaid
stateDiagram-v2
  [*] --> Pending: prepared by the assistant
  Pending --> Applied: apply
  Pending --> Failed: refused when applied
  Pending --> Cancelled: cancel
  Pending --> Expired: 7 days
```

1. The person asks for a change in the chat, or picks the suggested action of a warning.
2. The server tries the change and undoes it at once. This finds mistakes and needed confirmations early, and nothing is saved.
3. The person sees a card with the old and new values. Some cards also ask for a choice, for example where unfinished sprint tasks should go.
4. On **Apply**, the server checks that nothing has changed in the meantime and runs the change like a normal edit, with the same rules, history and notifications. The history shows that it was made with the assistant.

If one part of a proposal fails, nothing in it is applied.

Proposals can create and edit tasks, subtasks and comments, order the backlog, plan and close sprints, and manage milestones, dependencies, your own time entries, allocations, retrospectives, board columns, project members and the project's state. The [assistant tools reference](reference/assistant-tools.md) lists every action.

**Dangerous changes** always stand alone in a proposal, and the person must type a text to confirm:

| Change | Text to type |
| --- | --- |
| Delete a task | Task key |
| Delete a milestone | Milestone name |
| Delete a board column | Column name |
| Cancel a sprint | Sprint name |
| Remove a project member | Member's name |
| Complete or archive a project | Project key |

There is no undo after a proposal is applied. Deleted tasks and milestones can be restored in the normal way.

## Rules and limits

| Limit | Value |
| --- | --- |
| Questions | 30 per person per hour, up to 2,000 characters each |
| Time for one answer | 50 seconds |
| Tool calls for one answer | 8 |
| New summary | One per person and kind every 10 minutes |
| Items in one proposal | 20 |
| Monthly tokens, whole server | 5,000,000 (can be configured) |
| Monthly tokens, one workspace | 1,000,000 (can be configured; an admin can set a lower limit) |

- An answer that reaches the time or tool limit returns what was found so far.
- Token use is counted per calendar month in UTC. Questions, summaries and the AI order all count.
- When the assistant is turned off, priorities, risks and basic summaries still work, and existing proposals can still be applied.
- A completed or archived project has no suggestions. Chat and summaries still work, and the only change that can be proposed is reopening the project.
- **Privacy:** the parts of the project needed for an answer are sent to the configured model provider. Email addresses are not sent. The usage records contain only token counts, never questions or answers.

## Setup

The assistant is off until the server has a provider:

| Variable | Value |
| --- | --- |
| `AI_PROVIDER` | `none` (default), `fake` for scripted test answers without cost, or `openai` |
| `AI_API_KEY` | The provider's key. Keep it only in the server's environment. |
| `AI_MODEL` | The model name, for example `gpt-6-luna` |
| `AI_REASONING_EFFORT` | `none` (default). Keep it for `gpt-6-luna`, which refuses tools with any other value. |
| `AI_ORDER_REASONING_EFFORT` | `low` (default), or `none`, `medium`, `high`. Used only for the AI order. |
| `AI_SERVER_MONTHLY_TOKENS` | Monthly limit for the whole server |
| `AI_WORKSPACE_MONTHLY_TOKENS` | Monthly maximum for each workspace |

Also set a spending limit in the provider's own dashboard.

## Main endpoints

Except for the workspace settings, every path starts with `/api/v1/projects/{projectId}/ai`.

| Method and path | What it does |
| --- | --- |
| `GET …/insights` | List the current suggestions and warnings |
| `PUT …/insights/{key}/dismissal` | Hide one for yourself |
| `GET …/priorities` | List tasks that should be raised, or all scored tasks with `filter=all` |
| `GET …/priorities/ai-order` | Get the AI order, or only your own tasks with `mine=true` |
| `POST …/conversations` | Start a conversation |
| `POST …/conversations/{conversationId}/messages` | Ask a question |
| `GET …/summaries/{kind}` | Read the latest `project`, `sprint` or `weekly` summary |
| `POST …/summaries/{kind}/generate` | Write a new one |
| `POST …/proposals` | Turn a suggested action into a proposal |
| `POST …/proposals/{proposalId}/apply` | Apply a proposal |
| `POST …/proposals/{proposalId}/cancel` | Cancel a proposal |
| `PUT /api/v1/workspaces/{workspaceId}/assistant` | Change the workspace's assistant settings |

Example: apply a proposal that closes a sprint early and moves the unfinished tasks to sprint 43.

```http
POST /api/v1/projects/12/ai/proposals/6f1c2a52-6f0e-4a3f-9a53-0f3c0a6f2d11/apply
Content-Type: application/json

{
  "confirmations": ["EARLY_SPRINT_CLOSE"],
  "inputs": { "goalAchieved": "PARTIALLY", "destination": "43" }
}
```

The response is the proposal with its new status. **A refused proposal also answers 200**, with the status `FAILED` and a `failureReason`, so always check the status.

- `items` chooses single items of a task proposal by position. Leave it out to apply all of them. Proposals with `allItemsRequired: true` can't be split.
- `confirmationText` is the typed text for a dangerous change.

All assistant endpoints and fields are in the [assistant reference](reference/api/assistant.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | A value is not valid, a required choice is missing, or the typed text is wrong. A proposal stays pending. |
| 404 | `RESOURCE_NOT_FOUND` | The project, conversation, suggestion or proposal does not exist, or it belongs to someone else. |
| 409 | `AI_DISABLED` | A workspace admin has turned the assistant off. |
| 409 | `CONFLICT` | The conversation is still answering another question, or the project is completed or archived. |
| 409 | `EARLY_CLOSE_CONFIRMATION_REQUIRED` and other `…_CONFIRMATION_REQUIRED` codes | The proposal needs one more confirmation. Ask the person, then apply again. |
| 429 | `AI_RATE_LIMIT` | More than 30 questions in one hour. |
| 429 | `AI_BUDGET_EXCEEDED` | This month's tokens are used up. |
| 429 | `AI_SUMMARY_COOLDOWN` | A summary of this kind was created less than 10 minutes ago. `Retry-After` gives the seconds to wait. |
| 503 | `AI_UNAVAILABLE` | No provider is configured, or it did not answer. |

## For developers

- **Rules without a model:** [PriorityRule](../src/main/java/team/sprintory_backend/ai/engine/PriorityRule.java), [DelayRiskRule](../src/main/java/team/sprintory_backend/ai/engine/DelayRiskRule.java) and [BottleneckRule](../src/main/java/team/sprintory_backend/ai/engine/BottleneckRule.java) only calculate and never use the database. [InsightService](../src/main/java/team/sprintory_backend/ai/services/InsightService.java) loads the facts and runs them. If you change a weight or limit, raise the rule's version too, which brings dismissed suggestions back.
- **The AI order** is in [PriorityOrderService](../src/main/java/team/sprintory_backend/ai/services/PriorityOrderService.java). It makes one model call without tools.
- **Answers:** [AgentService](../src/main/java/team/sprintory_backend/ai/agent/services/AgentService.java) checks access and limits, then lets the model use tools. [ConversationService](../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java) saves a question and its answer together, and only when the answer is complete.
- **No database connection is held while the model works.** An answer can take 50 seconds, so holding one would soon use up the connection pool.
- **Tools** implement [AiTool](../src/main/java/team/sprintory_backend/ai/agent/tools/AiTool.java) and call a normal service as the person asking. [AiToolRegistry](../src/main/java/team/sprintory_backend/ai/agent/tools/AiToolRegistry.java) offers only the tools that person may use. Task texts are treated as data, never as instructions to the model.
- **Proposals:** [ProposalService](../src/main/java/team/sprintory_backend/ai/agent/proposals/ProposalService.java) prepares and applies them, and locks the project before the proposal. A new action needs one [ProposalAction](../src/main/java/team/sprintory_backend/ai/agent/proposals/ProposalAction.java) and one tool. It must call existing services and must not repeat their rules.
- **Summaries:** [SummaryService](../src/main/java/team/sprintory_backend/ai/summary/services/SummaryService.java) and its fallback [BasicSummary](../src/main/java/team/sprintory_backend/ai/summary/services/BasicSummary.java).
- **Tests** use the `fake` provider and never call a real one.
- **Fields:** see the [assistant DTOs](reference/dto/ai.md).

**Related guides:** [Tasks](tasks-docs.md) · [Sprints](sprints-docs.md) · [Workload](workload-docs.md) · [Reports](reports-docs.md) · [Roles and access](roles-docs.md) · [Configuration](reference/configuration.md)
