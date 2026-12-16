package team.sprintory_backend.attachment.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/**
 * Rename or describe a project file (docs/project-files-docs.md §3.3). Every field is optional;
 * absent means unchanged.
 */
public record UpdateProjectFileRequest(@Size(max = 255) String fileName,
                                       @Size(max = 500) String description,
                                       Boolean clearDescription) {

    public UpdateProjectFileRequest {
        clearDescription = clearDescription != null && clearDescription;
    }

    @AssertTrue(message = "File name must not be blank")
    public boolean isValidFileName() {
        return fileName == null || !fileName.isBlank();
    }

    @AssertTrue(message = "The description cannot be set and cleared together")
    public boolean isConsistent() {
        return !(clearDescription && description != null);
    }
}
