# Assistant — REST reference

20 controller operations. Routes and parameter declarations come from the Java source. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/workspaces/{workspaceId}/assistant` | [Get the workspace's assistant settings and this month's use [workspace admin]](#operation-1) | 200 |
| PUT | `/api/v1/workspaces/{workspaceId}/assistant` | [Turn the assistant on or off and set its monthly token limit [workspace admin]](#operation-2) | 200 |
| GET | `/api/v1/workspaces/{workspaceId}/assistant/usage` | [This month's assistant use by project and by person [workspace admin]](#operation-3) | 200 |
| POST | `/api/v1/projects/{projectId}/ai/proposals` | [Turn an insight's suggested action into a proposal [EDIT_TASKS or MANAGE_BACKLOG]](#operation-4) | 201 |
| GET | `/api/v1/projects/{projectId}/ai/proposals/{proposalId}` | [Get one of your own proposals [its user]](#operation-5) | 200 |
| POST | `/api/v1/projects/{projectId}/ai/proposals/{proposalId}/apply` | [Apply a proposal, or only its chosen items [its user, with the action's permission]](#operation-6) | 200 |
| POST | `/api/v1/projects/{projectId}/ai/proposals/{proposalId}/cancel` | [Cancel a pending proposal [its user]](#operation-7) | 200 |
| GET | `/api/v1/projects/{projectId}/ai/conversations` | [List your private assistant conversations](#operation-8) | 200 |
| POST | `/api/v1/projects/{projectId}/ai/conversations` | [Start a private assistant conversation](#operation-9) | 201 |
| PATCH | `/api/v1/projects/{projectId}/ai/conversations/{conversationId}` | [Rename your assistant conversation](#operation-10) | 200 |
| DELETE | `/api/v1/projects/{projectId}/ai/conversations/{conversationId}` | [Delete your assistant conversation and messages](#operation-11) | 204 |
| GET | `/api/v1/projects/{projectId}/ai/conversations/{conversationId}/messages` | [Read your saved assistant messages](#operation-12) | 200 |
| POST | `/api/v1/projects/{projectId}/ai/conversations/{conversationId}/messages` | [Ask the assistant and save the complete turn](#operation-13) | 201 |
| GET | `/api/v1/projects/{projectId}/ai/insights` | [List current project insights [VIEW_WORK]](#operation-14) | 200 |
| PUT | `/api/v1/projects/{projectId}/ai/insights/{key}/dismissal` | [Dismiss a current insight for yourself [VIEW_WORK]](#operation-15) | 204 |
| DELETE | `/api/v1/projects/{projectId}/ai/insights/{key}/dismissal` | [Undo your insight dismissal [VIEW_WORK]](#operation-16) | 204 |
| GET | `/api/v1/projects/{projectId}/ai/priorities` | [List open tasks in the suggested order, or only those that should be raised [VIEW_WORK]](#operation-17) | 200 |
| GET | `/api/v1/projects/{projectId}/ai/priorities/ai-order` | [Order the top 30 open tasks with the assistant's judgement, or the score order when it cannot [VIEW_WORK]](#operation-18) | 200 |
| GET | `/api/v1/projects/{projectId}/ai/summaries/{kind}` | [Read the latest shared progress summary](#operation-19) | 200 |
| POST | `/api/v1/projects/{projectId}/ai/summaries/{kind}/generate` | [Generate or regenerate a shared progress summary](#operation-20) | 200 |

## Operation 1

**GET `/api/v1/workspaces/{workspaceId}/assistant`** — Get the workspace's assistant settings and this month's use [workspace admin].

Handler: [AssistantSettingsController.get](../../../src/main/java/team/sprintory_backend/ai/agent/controllers/AssistantSettingsController.java#L28). Return declaration: `AssistantSettingsResponse` — [AssistantSettingsResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AssistantSettingsResponse.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AssistantSettingsService.get](../../../src/main/java/team/sprintory_backend/ai/agent/services/AssistantSettingsService.java#L80).

## Operation 2

**PUT `/api/v1/workspaces/{workspaceId}/assistant`** — Turn the assistant on or off and set its monthly token limit [workspace admin].

Handler: [AssistantSettingsController.update](../../../src/main/java/team/sprintory_backend/ai/agent/controllers/AssistantSettingsController.java#L35). Return declaration: `AssistantSettingsResponse` — [AssistantSettingsResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AssistantSettingsResponse.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `request` | `UpdateAssistantSettingsRequest` — [UpdateAssistantSettingsRequest](../../../src/main/java/team/sprintory_backend/ai/agent/dto/UpdateAssistantSettingsRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [AssistantSettingsService.update](../../../src/main/java/team/sprintory_backend/ai/agent/services/AssistantSettingsService.java#L86).

## Operation 3

**GET `/api/v1/workspaces/{workspaceId}/assistant/usage`** — This month's assistant use by project and by person [workspace admin].

Handler: [AssistantSettingsController.usage](../../../src/main/java/team/sprintory_backend/ai/agent/controllers/AssistantSettingsController.java#L43). Return declaration: `AssistantUsageResponse` — [AssistantUsageResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AssistantUsageResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AssistantSettingsService.usage](../../../src/main/java/team/sprintory_backend/ai/agent/services/AssistantSettingsService.java#L111).

## Operation 4

**POST `/api/v1/projects/{projectId}/ai/proposals`** — Turn an insight's suggested action into a proposal [EDIT_TASKS or MANAGE_BACKLOG].

Handler: [ProposalController.create](../../../src/main/java/team/sprintory_backend/ai/agent/controllers/ProposalController.java#L36). Return declaration: `ResponseEntity<ProposalResponse>` — [ProposalResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L16). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `CreateProposalRequest` — [CreateProposalRequest](../../../src/main/java/team/sprintory_backend/ai/agent/dto/CreateProposalRequest.java#L8) `@Valid @RequestBody` |

Direct domain delegate(s): [InsightProposals.create](../../../src/main/java/team/sprintory_backend/ai/agent/proposals/InsightProposals.java#L35).

## Operation 5

**GET `/api/v1/projects/{projectId}/ai/proposals/{proposalId}`** — Get one of your own proposals [its user].

Handler: [ProposalController.get](../../../src/main/java/team/sprintory_backend/ai/agent/controllers/ProposalController.java#L46). Return declaration: `ProposalResponse` — [ProposalResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `proposalId` | `UUID` `@PathVariable` |

Direct domain delegate(s): [ProposalService.get](../../../src/main/java/team/sprintory_backend/ai/agent/proposals/ProposalService.java#L118).

## Operation 6

**POST `/api/v1/projects/{projectId}/ai/proposals/{proposalId}/apply`** — Apply a proposal, or only its chosen items [its user, with the action's permission].

Handler: [ProposalController.apply](../../../src/main/java/team/sprintory_backend/ai/agent/controllers/ProposalController.java#L54). Return declaration: `ProposalResponse` — [ProposalResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `proposalId` | `UUID` `@PathVariable` |
| `request` | `ApplyProposalRequest` — [ApplyProposalRequest](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ApplyProposalRequest.java#L17) `@RequestBody(required = false)` |

Direct domain delegate(s): [ProposalService.apply](../../../src/main/java/team/sprintory_backend/ai/agent/proposals/ProposalService.java#L137).

## Operation 7

**POST `/api/v1/projects/{projectId}/ai/proposals/{proposalId}/cancel`** — Cancel a pending proposal [its user].

Handler: [ProposalController.cancel](../../../src/main/java/team/sprintory_backend/ai/agent/controllers/ProposalController.java#L63). Return declaration: `ProposalResponse` — [ProposalResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `proposalId` | `UUID` `@PathVariable` |

Direct domain delegate(s): [ProposalService.cancel](../../../src/main/java/team/sprintory_backend/ai/agent/proposals/ProposalService.java#L147).

## Operation 8

**GET `/api/v1/projects/{projectId}/ai/conversations`** — List your private assistant conversations.

Handler: [ConversationController.list](../../../src/main/java/team/sprintory_backend/ai/chat/controllers/ConversationController.java#L24). Return declaration: `PageResponse<ConversationResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `page` | `int` `@RequestParam(defaultValue = "0")` |
| `size` | `int` `@RequestParam(defaultValue = "20")` |

Direct domain delegate(s): [ConversationService.list](../../../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java#L56).

## Operation 9

**POST `/api/v1/projects/{projectId}/ai/conversations`** — Start a private assistant conversation.

Handler: [ConversationController.create](../../../src/main/java/team/sprintory_backend/ai/chat/controllers/ConversationController.java#L30). Return declaration: `ConversationResponse`. Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |

Direct domain delegate(s): [ConversationService.create](../../../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java#L66).

## Operation 10

**PATCH `/api/v1/projects/{projectId}/ai/conversations/{conversationId}`** — Rename your assistant conversation.

Handler: [ConversationController.rename](../../../src/main/java/team/sprintory_backend/ai/chat/controllers/ConversationController.java#L37). Return declaration: `ConversationResponse`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `conversationId` | `UUID` `@PathVariable` |
| `request` | `RenameRequest` `@Valid @RequestBody` |

Direct domain delegate(s): [ConversationService.rename](../../../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java#L73).

## Operation 11

**DELETE `/api/v1/projects/{projectId}/ai/conversations/{conversationId}`** — Delete your assistant conversation and messages.

Handler: [ConversationController.delete](../../../src/main/java/team/sprintory_backend/ai/chat/controllers/ConversationController.java#L43). Return declaration: `void`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `conversationId` | `UUID` `@PathVariable` |

Direct domain delegate(s): [ConversationService.delete](../../../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java#L84).

## Operation 12

**GET `/api/v1/projects/{projectId}/ai/conversations/{conversationId}/messages`** — Read your saved assistant messages.

Handler: [ConversationController.messages](../../../src/main/java/team/sprintory_backend/ai/chat/controllers/ConversationController.java#L49). Return declaration: `PageResponse<MessageResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [MessageResponse](../../../src/main/java/team/sprintory_backend/security/auth/dto/MessageResponse.java#L3). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `conversationId` | `UUID` `@PathVariable` |
| `page` | `int` `@RequestParam(defaultValue = "0")` |
| `size` | `int` `@RequestParam(defaultValue = "50")` |

Direct domain delegate(s): [ConversationService.messages](../../../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java#L95).

## Operation 13

**POST `/api/v1/projects/{projectId}/ai/conversations/{conversationId}/messages`** — Ask the assistant and save the complete turn.

Handler: [ConversationController.ask](../../../src/main/java/team/sprintory_backend/ai/chat/controllers/ConversationController.java#L55). Return declaration: `ChatTurnResponse`. Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `conversationId` | `UUID` `@PathVariable` |
| `request` | `QuestionRequest` `@Valid @RequestBody` |

Direct domain delegate(s): [ConversationService.ask](../../../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java#L105).

## Operation 14

**GET `/api/v1/projects/{projectId}/ai/insights`** — List current project insights [VIEW_WORK].

Handler: [InsightController.list](../../../src/main/java/team/sprintory_backend/ai/controllers/InsightController.java#L21). Return declaration: `InsightListResponse` — [InsightListResponse](../../../src/main/java/team/sprintory_backend/ai/dto/InsightListResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `type` | `InsightType` — [InsightType](../../../src/main/java/team/sprintory_backend/ai/models/InsightType.java#L3) `@RequestParam(required = false)` |
| `dismissed` | `boolean` `@RequestParam(defaultValue = "false")` |

Direct domain delegate(s): [InsightService.list](../../../src/main/java/team/sprintory_backend/ai/services/InsightService.java#L51).

## Operation 15

**PUT `/api/v1/projects/{projectId}/ai/insights/{key}/dismissal`** — Dismiss a current insight for yourself [VIEW_WORK].

Handler: [InsightController.dismiss](../../../src/main/java/team/sprintory_backend/ai/controllers/InsightController.java#L29). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `key` | `String` `@PathVariable` |

Direct domain delegate(s): [InsightService.dismiss](../../../src/main/java/team/sprintory_backend/ai/services/InsightService.java#L87).

## Operation 16

**DELETE `/api/v1/projects/{projectId}/ai/insights/{key}/dismissal`** — Undo your insight dismissal [VIEW_WORK].

Handler: [InsightController.undo](../../../src/main/java/team/sprintory_backend/ai/controllers/InsightController.java#L37). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `key` | `String` `@PathVariable` |

Direct domain delegate(s): [InsightService.undo](../../../src/main/java/team/sprintory_backend/ai/services/InsightService.java#L98).

## Operation 17

**GET `/api/v1/projects/{projectId}/ai/priorities`** — List open tasks in the suggested order, or only those that should be raised [VIEW_WORK].

Handler: [PriorityController.list](../../../src/main/java/team/sprintory_backend/ai/controllers/PriorityController.java#L28). Return declaration: `PageResponse<SuggestedPriorityResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [SuggestedPriorityResponse](../../../src/main/java/team/sprintory_backend/ai/dto/SuggestedPriorityResponse.java#L20). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `filter` | `String` `@RequestParam(defaultValue = "mismatches")` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [InsightService.priorities](../../../src/main/java/team/sprintory_backend/ai/services/InsightService.java#L65).

## Operation 18

**GET `/api/v1/projects/{projectId}/ai/priorities/ai-order`** — Order the top 30 open tasks with the assistant's judgement, or the score order when it cannot [VIEW_WORK].

Handler: [PriorityController.aiOrder](../../../src/main/java/team/sprintory_backend/ai/controllers/PriorityController.java#L42). Return declaration: `PriorityOrderResponse` — [PriorityOrderResponse](../../../src/main/java/team/sprintory_backend/ai/dto/PriorityOrderResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `mine` | `boolean` `@RequestParam(defaultValue = "false")` |

Direct domain delegate(s): [PriorityOrderService.order](../../../src/main/java/team/sprintory_backend/ai/services/PriorityOrderService.java#L103).

## Operation 19

**GET `/api/v1/projects/{projectId}/ai/summaries/{kind}`** — Read the latest shared progress summary.

Handler: [SummaryController.latest](../../../src/main/java/team/sprintory_backend/ai/summary/controllers/SummaryController.java#L19). Return declaration: `LatestSummaryResponse`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `kind` | `String` `@PathVariable` |
| `sprintId` | `Long` `@RequestParam(required = false)` |

Direct domain delegate(s): [SummaryService.latest](../../../src/main/java/team/sprintory_backend/ai/summary/services/SummaryService.java#L69).

## Operation 20

**POST `/api/v1/projects/{projectId}/ai/summaries/{kind}/generate`** — Generate or regenerate a shared progress summary.

Handler: [SummaryController.generate](../../../src/main/java/team/sprintory_backend/ai/summary/controllers/SummaryController.java#L26). Return declaration: `SummaryResponse`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `kind` | `String` `@PathVariable` |
| `sprintId` | `Long` `@RequestParam(required = false)` |

Direct domain delegate(s): [SummaryService.generate](../../../src/main/java/team/sprintory_backend/ai/summary/services/SummaryService.java#L76).
