package team.sprintory_backend.attachment.dto;

import team.sprintory_backend.common.dto.UserRef;

import java.time.Instant;

/**
 * One project file on the Files tab (docs/project-files-docs.md §2). The URLs are paths on the
 * API; {@code previewUrl} is null unless {@code image}. {@code canEdit} only shows or hides
 * rename, description and delete: the backend checks again.
 */
public record ProjectFileResponse(Long id,
                                  String fileName,
                                  String description,
                                  String contentType,
                                  long sizeBytes,
                                  boolean image,
                                  UserRef uploader,
                                  Instant uploadedAt,
                                  String downloadUrl,
                                  String previewUrl,
                                  long attachedTaskCount,
                                  boolean canEdit) {
}
