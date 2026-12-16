package team.sprintory_backend.task.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;

/**
 * Partial update: absent/null fields remain unchanged. Explicit clear flags let callers clear
 * nullable fields without losing the difference between "absent" and "null" in a JSON record.
 * Set labels to [] to remove all labels. Key and sprint are not editable here.
 */
public record UpdateTaskRequest(
        @Size(max = 255) String title,
        TaskType type,
        TaskPriority priority,
        @Positive Long statusId,
        @Positive Long assigneeId,
        @PositiveOrZero Integer estimate,
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> labels,
        String description,
        Boolean clearAssignee,
        Boolean clearEstimate,
        Boolean clearDescription,
        Boolean confirmOpenSubtasks,
        Boolean confirmBlocked,
        LocalDate startDate,
        LocalDate dueDate,
        Boolean clearDates,
        Boolean confirmScheduleConflict,
        List<@jakarta.validation.constraints.NotNull @Positive Long> assigneeIds
) {
    public UpdateTaskRequest(String title,
            TaskType type,
            TaskPriority priority,
            Long statusId,
            Long assigneeId,
            Integer estimate,
            List<String> labels,
            String description,
            Boolean clearAssignee,
            Boolean clearEstimate,
            Boolean clearDescription,
            Boolean confirmOpenSubtasks,
            Boolean confirmBlocked,
            LocalDate startDate,
            LocalDate dueDate,
            Boolean clearDates) {
        this(title, type, priority, statusId, assigneeId, estimate, labels, description, clearAssignee, clearEstimate, clearDescription, confirmOpenSubtasks, confirmBlocked, startDate, dueDate, clearDates, false, null);
    }

    /** Absent flags mean false. Jackson 3 rejects a missing field for a primitive boolean with 400. */
    public UpdateTaskRequest {
        clearAssignee = Boolean.TRUE.equals(clearAssignee);
        clearEstimate = Boolean.TRUE.equals(clearEstimate);
        clearDescription = Boolean.TRUE.equals(clearDescription);
        confirmOpenSubtasks = Boolean.TRUE.equals(confirmOpenSubtasks);
        confirmBlocked = Boolean.TRUE.equals(confirmBlocked);
        clearDates = Boolean.TRUE.equals(clearDates);
        confirmScheduleConflict = Boolean.TRUE.equals(confirmScheduleConflict);
    }

    public UpdateTaskRequest(String title, TaskType type, TaskPriority priority, Long statusId,
                             Long assigneeId, Integer estimate, List<String> labels, String description,
                             Boolean clearAssignee, Boolean clearEstimate, Boolean clearDescription,
                             Boolean confirmOpenSubtasks, Boolean confirmBlocked) {
        this(title, type, priority, statusId, assigneeId, estimate, labels, description,
                clearAssignee, clearEstimate, clearDescription, confirmOpenSubtasks, confirmBlocked,
                null, null, false, false, null);
    }

    public boolean changesDates() {
        return clearDates || startDate != null || dueDate != null;
    }

    /** Existing clients may keep their 11-field constructor. */
    public UpdateTaskRequest(String title, TaskType type, TaskPriority priority,
                             Long statusId, Long assigneeId, Integer estimate,
                             List<String> labels, String description, Boolean clearAssignee,
                             Boolean clearEstimate, Boolean clearDescription) {
        this(title, type, priority, statusId, assigneeId, estimate, labels, description,
                clearAssignee, clearEstimate, clearDescription, false, false);
    }

    public UpdateTaskRequest(String title, TaskType type, TaskPriority priority, Long statusId,
                             Long assigneeId, Integer estimate, List<String> labels, String description,
                             Boolean clearAssignee, Boolean clearEstimate, Boolean clearDescription,
                             Boolean confirmOpenSubtasks) {
        this(title,type,priority,statusId,assigneeId,estimate,labels,description,clearAssignee,
            clearEstimate,clearDescription,confirmOpenSubtasks,false);
    }

    @AssertTrue(message = "Title must not be blank")
    public boolean isValidTitle() {
        return title == null || !title.isBlank();
    }

    @AssertTrue(message = "A field cannot be set and cleared together")
    public boolean isConsistent() {
        return !(clearAssignee && (assigneeId != null || assigneeIds != null))
                && !(assigneeId != null && assigneeIds != null)
                && !(clearEstimate && estimate != null)
                && !(clearDescription && description != null);
    }
}
