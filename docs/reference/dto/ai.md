# ai — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## AgentAnswer

Record — [team.sprintory_backend.ai.agent.dto.AgentAnswer](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AgentAnswer.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `text` | `String` | — |
| `sources` | `List<InsightSource>` | — |
| `steps` | `List<AgentRun.Step>` | — |
| `proposalIds` | `List<UUID>` | — |
| `stopReason` | `StopReason` | — |

## AgentAnswer.StopReason

Enum — [team.sprintory_backend.ai.agent.dto.AgentAnswer.StopReason](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AgentAnswer.java#L13).

Values: `COMPLETED`, `TOOL_LIMIT`, `TIME_LIMIT`.

## AgentMessage

Record — [team.sprintory_backend.ai.agent.dto.AgentMessage](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AgentMessage.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `role` | `Role` | — |
| `text` | `String` | — |

## AgentMessage.Role

Enum — [team.sprintory_backend.ai.agent.dto.AgentMessage.Role](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AgentMessage.java#L6).

Values: `USER`, `ASSISTANT`.

## ApplyProposalRequest

Record — [team.sprintory_backend.ai.agent.dto.ApplyProposalRequest](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ApplyProposalRequest.java#L17).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `items` | `List<Integer>` | — |
| `confirmations` | `Set<ConfirmationType>` | — |
| `confirmationText` | `String` | — |
| `inputs` | `Map<String, String>` | — |

Constructor handling: [line 20](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ApplyProposalRequest.java#L20), [line 25](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ApplyProposalRequest.java#L25).

## AssistantSettingsResponse

Record — [team.sprintory_backend.ai.agent.dto.AssistantSettingsResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AssistantSettingsResponse.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `enabled` | `boolean` | — |
| `monthlyTokenLimit` | `Long` | — |
| `effectiveLimit` | `long` | — |
| `maximumLimit` | `long` | — |
| `usedTokens` | `long` | — |
| `serverLimitReached` | `boolean` | — |
| `available` | `boolean` | — |
| `month` | `String` | — |

## AssistantUsageResponse

Record — [team.sprintory_backend.ai.agent.dto.AssistantUsageResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AssistantUsageResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `month` | `String` | — |
| `totalTokens` | `long` | — |
| `effectiveLimit` | `long` | — |
| `byProject` | `List<ProjectUsage>` | — |
| `byUser` | `List<UserUsage>` | — |

## AssistantUsageResponse.ProjectUsage

Record — [team.sprintory_backend.ai.agent.dto.AssistantUsageResponse.ProjectUsage](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AssistantUsageResponse.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `projectName` | `String` | — |
| `calls` | `long` | — |
| `promptTokens` | `long` | — |
| `completionTokens` | `long` | — |
| `totalTokens` | `long` | — |

## AssistantUsageResponse.UserUsage

Record — [team.sprintory_backend.ai.agent.dto.AssistantUsageResponse.UserUsage](../../../src/main/java/team/sprintory_backend/ai/agent/dto/AssistantUsageResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `name` | `String` | — |
| `calls` | `long` | — |
| `promptTokens` | `long` | — |
| `completionTokens` | `long` | — |
| `totalTokens` | `long` | — |

## CreateProposalRequest

Record — [team.sprintory_backend.ai.agent.dto.CreateProposalRequest](../../../src/main/java/team/sprintory_backend/ai/agent/dto/CreateProposalRequest.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `String` | `@NotBlank` |
| `parameters` | `Parameters` | `@NotNull` |

## CreateProposalRequest.Parameters

Record — [team.sprintory_backend.ai.agent.dto.CreateProposalRequest.Parameters](../../../src/main/java/team/sprintory_backend/ai/agent/dto/CreateProposalRequest.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `taskId` | `Long` | — |
| `priority` | `TaskPriority` | — |
| `assigneeId` | `Long` | — |
| `position` | `String` | — |

Constructor handling: [line 12](../../../src/main/java/team/sprintory_backend/ai/agent/dto/CreateProposalRequest.java#L12).

## ProposalResponse

Record — [team.sprintory_backend.ai.agent.dto.ProposalResponse](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `UUID` | — |
| `projectId` | `Long` | — |
| `status` | `ProposalStatus` | — |
| `actionType` | `String` | — |
| `parameters` | `Map<String, Object>` | — |
| `preview` | `Preview` | — |
| `destructive` | `boolean` | — |
| `confirmationText` | `String` | — |
| `confirmations` | `List<Confirmation>` | — |
| `sources` | `List<InsightSource>` | — |
| `failureReason` | `String` | — |
| `results` | `List<Result>` | — |
| `createdAt` | `Instant` | — |
| `expiresAt` | `Instant` | — |
| `allItemsRequired` | `boolean` | — |

## ProposalResponse.Change

Record — [team.sprintory_backend.ai.agent.dto.ProposalResponse.Change](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L47).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `field` | `String` | — |
| `current` | `String` | — |
| `proposed` | `String` | — |

Constructor handling: [line 51](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L51).

## ProposalResponse.Choice

Record — [team.sprintory_backend.ai.agent.dto.ProposalResponse.Choice](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L37).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `value` | `String` | — |
| `label` | `String` | — |

## ProposalResponse.Confirmation

Record — [team.sprintory_backend.ai.agent.dto.ProposalResponse.Confirmation](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L61).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `ConfirmationType` | — |
| `message` | `String` | — |

## ProposalResponse.InputField

Record — [team.sprintory_backend.ai.agent.dto.ProposalResponse.InputField](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L40).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | — |
| `label` | `String` | — |
| `kind` | `InputKind` | — |
| `maxLength` | `Integer` | — |
| `choices` | `List<Choice>` | — |

Constructor handling: [line 41](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L41).

## ProposalResponse.InputKind

Enum — [team.sprintory_backend.ai.agent.dto.ProposalResponse.InputKind](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L35).

Values: `TEXT`, `SELECT`.

## ProposalResponse.Preview

Record — [team.sprintory_backend.ai.agent.dto.ProposalResponse.Preview](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L23).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `summary` | `String` | — |
| `items` | `List<PreviewItem>` | — |

## ProposalResponse.PreviewItem

Record — [team.sprintory_backend.ai.agent.dto.ProposalResponse.PreviewItem](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L25).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `label` | `String` | — |
| `changes` | `List<Change>` | — |
| `inputs` | `List<InputField>` | — |

Constructor handling: [line 26](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L26), [line 30](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L30).

## ProposalResponse.Result

Record — [team.sprintory_backend.ai.agent.dto.ProposalResponse.Result](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L64).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `item` | `Integer` | — |
| `source` | `InsightSource` | — |
| `warning` | `String` | — |
| `inputs` | `Map<String, String>` | — |

Constructor handling: [line 65](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L65), [line 69](../../../src/main/java/team/sprintory_backend/ai/agent/dto/ProposalResponse.java#L69).

## UpdateAssistantSettingsRequest

Record — [team.sprintory_backend.ai.agent.dto.UpdateAssistantSettingsRequest](../../../src/main/java/team/sprintory_backend/ai/agent/dto/UpdateAssistantSettingsRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `enabled` | `Boolean` | `@NotNull` |
| `monthlyTokenLimit` | `Long` | `@Positive` |

## ProposalStatus

Enum — [team.sprintory_backend.ai.agent.models.ProposalStatus](../../../src/main/java/team/sprintory_backend/ai/agent/models/ProposalStatus.java#L4).

Values: `PENDING`, `APPLIED`, `CANCELLED`, `FAILED`, `EXPIRED`.

## ConfirmationType

Enum — [team.sprintory_backend.ai.agent.proposals.ConfirmationType](../../../src/main/java/team/sprintory_backend/ai/agent/proposals/ConfirmationType.java#L9).

Values: `EARLY_SPRINT_CLOSE`, `OPEN_SUBTASKS`, `BLOCKED_TASK`, `SCHEDULE_CONFLICT`.

## AgentRun.Step

Record — [team.sprintory_backend.ai.agent.tools.AgentRun.Step](../../../src/main/java/team/sprintory_backend/ai/agent/tools/AgentRun.java#L18).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `tool` | `String` | — |
| `label` | `String` | — |
| `status` | `ToolResult.Status` | — |

## ToolResult.Status

Enum — [team.sprintory_backend.ai.agent.tools.ToolResult.Status](../../../src/main/java/team/sprintory_backend/ai/agent/tools/ToolResult.java#L19).

Values: `OK`, `ERROR`.

## ChatDtos

Class — [team.sprintory_backend.ai.chat.dto.ChatDtos](../../../src/main/java/team/sprintory_backend/ai/chat/dto/ChatDtos.java#L15).

Constructor handling: [line 16](../../../src/main/java/team/sprintory_backend/ai/chat/dto/ChatDtos.java#L16).

## ChatDtos.ChatTurnResponse

Record — [team.sprintory_backend.ai.chat.dto.ChatDtos.ChatTurnResponse](../../../src/main/java/team/sprintory_backend/ai/chat/dto/ChatDtos.java#L26).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `conversation` | `ConversationResponse` | — |
| `userMessage` | `MessageResponse` | — |
| `assistantMessage` | `MessageResponse` | — |

## ChatDtos.ConversationResponse

Record — [team.sprintory_backend.ai.chat.dto.ChatDtos.ConversationResponse](../../../src/main/java/team/sprintory_backend/ai/chat/dto/ChatDtos.java#L20).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `UUID` | — |
| `projectId` | `long` | — |
| `title` | `String` | — |
| `createdAt` | `Instant` | — |
| `lastMessageAt` | `Instant` | — |
| `expiresAt` | `Instant` | — |

## ChatDtos.MessageResponse

Record — [team.sprintory_backend.ai.chat.dto.ChatDtos.MessageResponse](../../../src/main/java/team/sprintory_backend/ai/chat/dto/ChatDtos.java#L22).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `UUID` | — |
| `conversationId` | `UUID` | — |
| `role` | `AgentMessage.Role` | — |
| `text` | `String` | — |
| `sources` | `List<InsightSource>` | — |
| `steps` | `List<AgentRun.Step>` | — |
| `proposalIds` | `List<UUID>` | — |
| `proposals` | `List<ProposalResponse>` | — |
| `stopReason` | `AgentAnswer.StopReason` | — |
| `createdAt` | `Instant` | — |

## ChatDtos.QuestionRequest

Record — [team.sprintory_backend.ai.chat.dto.ChatDtos.QuestionRequest](../../../src/main/java/team/sprintory_backend/ai/chat/dto/ChatDtos.java#L19).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `message` | `String` | `@NotBlank @Size(max = 2000)` |

## ChatDtos.RenameRequest

Record — [team.sprintory_backend.ai.chat.dto.ChatDtos.RenameRequest](../../../src/main/java/team/sprintory_backend/ai/chat/dto/ChatDtos.java#L18).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `title` | `String` | `@NotBlank @Size(max = 120)` |

## InsightListResponse

Record — [team.sprintory_backend.ai.dto.InsightListResponse](../../../src/main/java/team/sprintory_backend/ai/dto/InsightListResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `insights` | `List<InsightResponse>` | — |
| `today` | `LocalDate` | — |

Constructor handling: [line 7](../../../src/main/java/team/sprintory_backend/ai/dto/InsightListResponse.java#L7).

## InsightResponse

Record — [team.sprintory_backend.ai.dto.InsightResponse](../../../src/main/java/team/sprintory_backend/ai/dto/InsightResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `key` | `String` | — |
| `type` | `InsightType` | — |
| `severity` | `InsightSeverity` | — |
| `score` | `int` | — |
| `title` | `String` | — |
| `subject` | `InsightSubject` | — |
| `explanation` | `InsightExplanation` | — |
| `suggestedActions` | `List<SuggestedAction>` | — |
| `dismissed` | `boolean` | — |

## PriorityOrderResponse

Record — [team.sprintory_backend.ai.dto.PriorityOrderResponse](../../../src/main/java/team/sprintory_backend/ai/dto/PriorityOrderResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `source` | `Source` | — |
| `fallback` | `Fallback` | — |
| `orderedAt` | `Instant` | — |
| `today` | `LocalDate` | — |
| `rows` | `List<Row>` | — |

`fallback` is `null` when the source is `AI`. `orderedAt` is `null` when the source is `SCORE`.

## PriorityOrderResponse.Fallback

Enum — [team.sprintory_backend.ai.dto.PriorityOrderResponse.Fallback](../../../src/main/java/team/sprintory_backend/ai/dto/PriorityOrderResponse.java#L21).

Values: `AI_OFF`, `UNAVAILABLE`, `BUDGET`, `FAILED`.

## PriorityOrderResponse.Row

Record — [team.sprintory_backend.ai.dto.PriorityOrderResponse.Row](../../../src/main/java/team/sprintory_backend/ai/dto/PriorityOrderResponse.java#L28).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `position` | `int` | — |
| `scorePosition` | `int` | — |
| `taskId` | `long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `statusName` | `String` | — |
| `assignees` | `List<String>` | — |
| `dueDate` | `LocalDate` | — |
| `score` | `int` | — |
| `currentPriority` | `TaskPriority` | — |
| `suggestedPriority` | `TaskPriority` | — |
| `blocked` | `boolean` | — |
| `hint` | `String` | — |
| `reason` | `String` | — |
| `assumedBlocker` | `TaskRef` | — |

## PriorityOrderResponse.Source

Enum — [team.sprintory_backend.ai.dto.PriorityOrderResponse.Source](../../../src/main/java/team/sprintory_backend/ai/dto/PriorityOrderResponse.java#L19).

Values: `AI`, `SCORE`.

## SuggestedPriorityResponse

Record — [team.sprintory_backend.ai.dto.SuggestedPriorityResponse](../../../src/main/java/team/sprintory_backend/ai/dto/SuggestedPriorityResponse.java#L20).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `position` | `int` | — |
| `taskId` | `long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `type` | `TaskType` | — |
| `statusName` | `String` | — |
| `sprintId` | `Long` | — |
| `dueDate` | `LocalDate` | — |
| `score` | `int` | — |
| `currentPriority` | `TaskPriority` | — |
| `suggestedPriority` | `TaskPriority` | — |
| `mismatch` | `boolean` | — |
| `blocked` | `boolean` | — |
| `blockers` | `List<TaskRef>` | — |
| `hint` | `String` | — |
| `explanation` | `InsightExplanation` | — |
| `suggestedActions` | `List<SuggestedAction>` | — |
| `insightKey` | `String` | — |
| `dismissed` | `boolean` | — |

## InsightExplanation

Record — [team.sprintory_backend.ai.models.InsightExplanation](../../../src/main/java/team/sprintory_backend/ai/models/InsightExplanation.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `factors` | `List<InsightFactor>` | — |
| `sources` | `List<InsightSource>` | — |
| `ruleVersion` | `String` | — |

Constructor handling: [line 6](../../../src/main/java/team/sprintory_backend/ai/models/InsightExplanation.java#L6).

## InsightFactor

Record — [team.sprintory_backend.ai.models.InsightFactor](../../../src/main/java/team/sprintory_backend/ai/models/InsightFactor.java#L3).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `label` | `String` | — |
| `value` | `Object` | — |
| `weight` | `double` | — |
| `contribution` | `double` | — |

Constructor handling: [line 4](../../../src/main/java/team/sprintory_backend/ai/models/InsightFactor.java#L4).

## InsightSeverity

Enum — [team.sprintory_backend.ai.models.InsightSeverity](../../../src/main/java/team/sprintory_backend/ai/models/InsightSeverity.java#L3).

Values: `INFO`, `WARNING`, `CRITICAL`.

## InsightSource

Record — [team.sprintory_backend.ai.models.InsightSource](../../../src/main/java/team/sprintory_backend/ai/models/InsightSource.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `SourceType` | — |
| `id` | `long` | — |
| `label` | `String` | — |
| `link` | `String` | — |

Constructor handling: [line 8](../../../src/main/java/team/sprintory_backend/ai/models/InsightSource.java#L8).

## InsightSubject

Record — [team.sprintory_backend.ai.models.InsightSubject](../../../src/main/java/team/sprintory_backend/ai/models/InsightSubject.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `SubjectType` | — |
| `id` | `long` | — |
| `label` | `String` | — |

Constructor handling: [line 6](../../../src/main/java/team/sprintory_backend/ai/models/InsightSubject.java#L6).

## InsightType

Enum — [team.sprintory_backend.ai.models.InsightType](../../../src/main/java/team/sprintory_backend/ai/models/InsightType.java#L3).

Values: `PRIORITY`, `DELAY_RISK`, `BOTTLENECK`.

## SourceType

Enum — [team.sprintory_backend.ai.models.SourceType](../../../src/main/java/team/sprintory_backend/ai/models/SourceType.java#L3).

Values: `TASK`, `PERSON`, `SPRINT`, `COLUMN`, `PROJECT`, `MILESTONE`, `DEPENDENCY`, `WORKLOAD`, `REPORT`.

## SubjectType

Enum — [team.sprintory_backend.ai.models.SubjectType](../../../src/main/java/team/sprintory_backend/ai/models/SubjectType.java#L3).

Values: `TASK`, `PERSON`, `SPRINT`, `COLUMN`, `MILESTONE`.

## SuggestedAction

Record — [team.sprintory_backend.ai.models.SuggestedAction](../../../src/main/java/team/sprintory_backend/ai/models/SuggestedAction.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `label` | `String` | — |
| `type` | `String` | — |
| `parameters` | `Map<String, Object>` | — |
| `requiredPermission` | `ProjectPermission` | — |

Constructor handling: [line 10](../../../src/main/java/team/sprintory_backend/ai/models/SuggestedAction.java#L10).

## SummaryDtos

Class — [team.sprintory_backend.ai.summary.dto.SummaryDtos](../../../src/main/java/team/sprintory_backend/ai/summary/dto/SummaryDtos.java#L12).

Constructor handling: [line 13](../../../src/main/java/team/sprintory_backend/ai/summary/dto/SummaryDtos.java#L13).

## SummaryDtos.Author

Record — [team.sprintory_backend.ai.summary.dto.SummaryDtos.Author](../../../src/main/java/team/sprintory_backend/ai/summary/dto/SummaryDtos.java#L23).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `long` | — |
| `name` | `String` | — |

## SummaryDtos.KeyNumber

Record — [team.sprintory_backend.ai.summary.dto.SummaryDtos.KeyNumber](../../../src/main/java/team/sprintory_backend/ai/summary/dto/SummaryDtos.java#L22).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `key` | `String` | — |
| `label` | `String` | — |
| `value` | `long` | — |
| `unit` | `String` | — |

## SummaryDtos.Kind

Enum — [team.sprintory_backend.ai.summary.dto.SummaryDtos.Kind](../../../src/main/java/team/sprintory_backend/ai/summary/dto/SummaryDtos.java#L14).

Values: `PROJECT`, `SPRINT`, `WEEKLY`.

## SummaryDtos.LatestSummaryResponse

Record — [team.sprintory_backend.ai.summary.dto.SummaryDtos.LatestSummaryResponse](../../../src/main/java/team/sprintory_backend/ai/summary/dto/SummaryDtos.java#L28).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `summary` | `SummaryResponse` | — |

## SummaryDtos.Mode

Enum — [team.sprintory_backend.ai.summary.dto.SummaryDtos.Mode](../../../src/main/java/team/sprintory_backend/ai/summary/dto/SummaryDtos.java#L21).

Values: `AI`, `BASIC`.

## SummaryDtos.SummaryResponse

Record — [team.sprintory_backend.ai.summary.dto.SummaryDtos.SummaryResponse](../../../src/main/java/team/sprintory_backend/ai/summary/dto/SummaryDtos.java#L24).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `UUID` | — |
| `projectId` | `long` | — |
| `kind` | `Kind` | — |
| `sprintId` | `Long` | — |
| `text` | `String` | — |
| `mode` | `Mode` | — |
| `keyNumbers` | `List<KeyNumber>` | — |
| `sources` | `List<InsightSource>` | — |
| `generatedBy` | `Author` | — |
| `generatedAt` | `Instant` | — |
| `reportDate` | `LocalDate` | — |
| `periodFrom` | `LocalDate` | — |
| `periodTo` | `LocalDate` | — |
| `riskComparisonAt` | `Instant` | — |
