package team.sprintory_backend.attachment.dto;

/** A live task a project file is attached to; {@code parentTaskId} is set for a subtask (§3.6). */
public record ProjectFileTask(Long id, String key, String title, Long parentTaskId) {
}
