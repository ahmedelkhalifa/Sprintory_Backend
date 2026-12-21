# Slack integration — REST reference

7 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/integrations/slack` | [List connected Slack channels and switches](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/integrations/slack/authorize` | [Start Slack authorization [integration manager]](#operation-2) | 200 |
| POST | `/api/v1/projects/{projectId}/integrations/slack/callback` | [Complete Slack authorization [integration manager]](#operation-3) | 200 |
| POST | `/api/v1/projects/{projectId}/integrations/slack/cancel` | [Cancel Slack authorization [integration manager]](#operation-4) | 204 |
| PATCH | `/api/v1/projects/{projectId}/integrations/slack/channels/{id}` | [Update Slack channel switches [integration manager]](#operation-5) | 200 |
| DELETE | `/api/v1/projects/{projectId}/integrations/slack/channels/{id}` | [Disconnect a Slack channel [integration manager]](#operation-6) | 204 |
| POST | `/api/v1/projects/{projectId}/integrations/slack/channels/{id}/test` | [Send a Slack webhook test message [integration manager]](#operation-7) | 204 |

## Operation 1

**GET `/api/v1/projects/{projectId}/integrations/slack`** — List connected Slack channels and switches.

Handler: [SlackController.settings](../../../src/main/java/team/sprintory_backend/slack/controllers/SlackController.java#L26). Return declaration: `SlackSettings` — [SlackSettings](../../../src/main/java/team/sprintory_backend/slack/dto/SlackSettings.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |

Direct domain delegate(s): [SlackService.settings](../../../src/main/java/team/sprintory_backend/slack/services/SlackService.java#L48).

## Operation 2

**POST `/api/v1/projects/{projectId}/integrations/slack/authorize`** — Start Slack authorization [integration manager].

Handler: [SlackController.authorize](../../../src/main/java/team/sprintory_backend/slack/controllers/SlackController.java#L32). Return declaration: `SlackAuthorization` — [SlackAuthorization](../../../src/main/java/team/sprintory_backend/slack/dto/SlackAuthorization.java#L3). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |

Direct domain delegate(s): [SlackService.authorize](../../../src/main/java/team/sprintory_backend/slack/services/SlackService.java#L57).

## Operation 3

**POST `/api/v1/projects/{projectId}/integrations/slack/callback`** — Complete Slack authorization [integration manager].

Handler: [SlackController.callback](../../../src/main/java/team/sprintory_backend/slack/controllers/SlackController.java#L38). Return declaration: `SlackChannel` — [SlackChannel](../../../src/main/java/team/sprintory_backend/slack/dto/SlackChannel.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `request` | `SlackCallbackRequest` — [SlackCallbackRequest](../../../src/main/java/team/sprintory_backend/slack/dto/SlackCallbackRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [SlackService.callback](../../../src/main/java/team/sprintory_backend/slack/services/SlackService.java#L74).

## Operation 4

**POST `/api/v1/projects/{projectId}/integrations/slack/cancel`** — Cancel Slack authorization [integration manager].

Handler: [SlackController.cancel](../../../src/main/java/team/sprintory_backend/slack/controllers/SlackController.java#L45). Return declaration: `void`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `request` | `SlackCancelRequest` — [SlackCancelRequest](../../../src/main/java/team/sprintory_backend/slack/dto/SlackCancelRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [SlackService.cancel](../../../src/main/java/team/sprintory_backend/slack/services/SlackService.java#L66).

## Operation 5

**PATCH `/api/v1/projects/{projectId}/integrations/slack/channels/{id}`** — Update Slack channel switches [integration manager].

Handler: [SlackController.switches](../../../src/main/java/team/sprintory_backend/slack/controllers/SlackController.java#L52). Return declaration: `SlackChannel` — [SlackChannel](../../../src/main/java/team/sprintory_backend/slack/dto/SlackChannel.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `id` | `long` `@PathVariable` |
| `r` | `SlackSwitchRequest` — [SlackSwitchRequest](../../../src/main/java/team/sprintory_backend/slack/dto/SlackSwitchRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [SlackService.switches](../../../src/main/java/team/sprintory_backend/slack/services/SlackService.java#L95).

## Operation 6

**DELETE `/api/v1/projects/{projectId}/integrations/slack/channels/{id}`** — Disconnect a Slack channel [integration manager].

Handler: [SlackController.disconnect](../../../src/main/java/team/sprintory_backend/slack/controllers/SlackController.java#L60). Return declaration: `void`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `id` | `long` `@PathVariable` |

Direct domain delegate(s): [SlackService.disconnect](../../../src/main/java/team/sprintory_backend/slack/services/SlackService.java#L126).

## Operation 7

**POST `/api/v1/projects/{projectId}/integrations/slack/channels/{id}/test`** — Send a Slack webhook test message [integration manager].

Handler: [SlackController.test](../../../src/main/java/team/sprintory_backend/slack/controllers/SlackController.java#L67). Return declaration: `void`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `long` `@PathVariable` |
| `id` | `long` `@PathVariable` |

Direct domain delegate(s): [SlackService.test](../../../src/main/java/team/sprintory_backend/slack/services/SlackService.java#L135).
