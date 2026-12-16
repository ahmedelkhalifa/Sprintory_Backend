package team.sprintory_backend.attachment.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Attach a project file to a sprint's top-level tasks or to chosen tasks
 * (docs/project-files-docs.md §3.7). Exactly one of the two.
 */
public record AttachProjectFileRequest(@Positive Long sprintId,
                                       @Size(min = 1, max = 100) List<@Positive Long> taskIds) {

    @AssertTrue(message = "Send either sprintId or taskIds")
    public boolean isOneTarget() {
        return (sprintId == null) != (taskIds == null);
    }
}
