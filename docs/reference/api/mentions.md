# Mentions — REST reference

1 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/mentionables` | [List the people and teams I can mention in a project](#operation-1) | 200 |

## Operation 1

**GET `/api/v1/projects/{projectId}/mentionables`** — List the people and teams I can mention in a project.

Handler: [MentionController.mentionables](../../../src/main/java/team/sprintory_backend/mention/controllers/MentionController.java#L25). Return declaration: `MentionablesResponse` — [MentionablesResponse](../../../src/main/java/team/sprintory_backend/mention/dto/MentionablesResponse.java#L9). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `q` | `String` `@RequestParam(required = false)` |

Direct domain delegate(s): [MentionService.mentionables](../../../src/main/java/team/sprintory_backend/mention/services/MentionService.java#L114).
