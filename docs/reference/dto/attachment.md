# attachment — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## AttachProjectFileRequest

Record — [team.sprintory_backend.attachment.dto.AttachProjectFileRequest](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachProjectFileRequest.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@Positive` |
| `taskIds` | `List<@Positive Long>` | `@Size(min = 1, max = 100)` |

## AttachProjectFileResponse

Record — [team.sprintory_backend.attachment.dto.AttachProjectFileResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachProjectFileResponse.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `attached` | `int` | — |
| `alreadyAttached` | `int` | — |

## AttachmentFile

Record — [team.sprintory_backend.attachment.dto.AttachmentFile](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachmentFile.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `fileName` | `String` | — |
| `contentType` | `String` | — |
| `sizeBytes` | `long` | — |
| `content` | `Resource` | — |

## AttachmentResponse

Record — [team.sprintory_backend.attachment.dto.AttachmentResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachmentResponse.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `taskId` | `Long` | — |
| `source` | `Source` | — |
| `fileName` | `String` | — |
| `description` | `String` | — |
| `contentType` | `String` | — |
| `sizeBytes` | `long` | — |
| `image` | `boolean` | — |
| `uploader` | `Uploader` | — |
| `uploadedAt` | `Instant` | — |
| `downloadUrl` | `String` | — |
| `previewUrl` | `String` | — |
| `canDelete` | `boolean` | — |

## AttachmentResponse.Source

Enum — [team.sprintory_backend.attachment.dto.AttachmentResponse.Source](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachmentResponse.java#L27).

Values: `TASK`, `PROJECT`.

## AttachmentResponse.Uploader

Record — [team.sprintory_backend.attachment.dto.AttachmentResponse.Uploader](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachmentResponse.java#L30).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

## ImageFile

Record — [team.sprintory_backend.attachment.dto.ImageFile](../../../src/main/java/team/sprintory_backend/attachment/dto/ImageFile.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `key` | `String` | — |
| `content` | `Resource` | — |

## ProjectFileOrder

Enum — [team.sprintory_backend.attachment.dto.ProjectFileOrder](../../../src/main/java/team/sprintory_backend/attachment/dto/ProjectFileOrder.java#L12).

Values: `NEWEST`, `NAME`, `SIZE`.

## ProjectFileResponse

Record — [team.sprintory_backend.attachment.dto.ProjectFileResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/ProjectFileResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `fileName` | `String` | — |
| `description` | `String` | — |
| `contentType` | `String` | — |
| `sizeBytes` | `long` | — |
| `image` | `boolean` | — |
| `uploader` | `UserRef` | — |
| `uploadedAt` | `Instant` | — |
| `downloadUrl` | `String` | — |
| `previewUrl` | `String` | — |
| `attachedTaskCount` | `long` | — |
| `canEdit` | `boolean` | — |

## ProjectFileTask

Record — [team.sprintory_backend.attachment.dto.ProjectFileTask](../../../src/main/java/team/sprintory_backend/attachment/dto/ProjectFileTask.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `parentTaskId` | `Long` | — |

## UpdateProjectFileRequest

Record — [team.sprintory_backend.attachment.dto.UpdateProjectFileRequest](../../../src/main/java/team/sprintory_backend/attachment/dto/UpdateProjectFileRequest.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `fileName` | `String` | `@Size(max = 255)` |
| `description` | `String` | `@Size(max = 500)` |
| `clearDescription` | `Boolean` | — |

Constructor handling: [line 14](../../../src/main/java/team/sprintory_backend/attachment/dto/UpdateProjectFileRequest.java#L14).

## AttachmentType

Enum — [team.sprintory_backend.attachment.models.AttachmentType](../../../src/main/java/team/sprintory_backend/attachment/models/AttachmentType.java#L13).

Values: `PDF`, `DOCX`, `XLSX`, `PPTX`, `TXT`, `MD`, `CSV`, `PNG`, `JPEG`, `GIF`, `WEBP`, `ZIP`.
