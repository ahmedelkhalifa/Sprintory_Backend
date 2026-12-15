package team.sprintory_backend.attachment.dto;

import java.time.Instant;

/**
 * One item of a task's attachments list (docs/attachments-docs.md §2): the task's own upload
 * ({@code TASK}) or a project file attached to it ({@code PROJECT}, docs/project-files-docs.md
 * §3.9). For a project file {@code id} is the project file's id, {@code uploader} / {@code
 * uploadedAt} say who attached it and when, and {@code canDelete} means "may detach". The URLs
 * are paths on the API; {@code previewUrl} is null unless {@code image}. {@code canDelete} only
 * shows or hides the button: the backend checks again.
 */
public record AttachmentResponse(Long id,
                                 Long taskId,
                                 Source source,
                                 String fileName,
                                 String description,
                                 String contentType,
                                 long sizeBytes,
                                 boolean image,
                                 Uploader uploader,
                                 Instant uploadedAt,
                                 String downloadUrl,
                                 String previewUrl,
                                 boolean canDelete) {

    public enum Source { TASK, PROJECT }

    /** Null in the response when the uploader's account no longer exists. */
    public record Uploader(Long id, String name) {
    }
}