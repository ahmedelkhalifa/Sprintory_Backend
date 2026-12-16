package team.sprintory_backend.attachment.dto;

/** How many tasks got the file, and how many already had it (docs/project-files-docs.md §3.7). */
public record AttachProjectFileResponse(int attached, int alreadyAttached) {
}
