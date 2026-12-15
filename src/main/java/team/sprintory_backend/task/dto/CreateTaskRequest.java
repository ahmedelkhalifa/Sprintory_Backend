package team.sprintory_backend.task.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;

/**
 * Task creation. The backend generates key, default board status, and sprint assignment;
 * the client must not choose them. Null type/priority means TASK/MEDIUM.
 */
public record CreateTaskRequest(
        @NotBlank @Size(max = 255) String title,
        TaskType type,
        TaskPriority priority,
        @Positive Long assigneeId,
        @PositiveOrZero Integer estimate,
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> labels,
        String description,
        LocalDate startDate,
        LocalDate dueDate,
        List<@jakarta.validation.constraints.NotNull @Positive Long> assigneeIds
) {
    public CreateTaskRequest(String title,
            TaskType type,
            TaskPriority priority,
            Long assigneeId,
            Integer estimate,
            List<String> labels,
            String description,
            LocalDate startDate,
            LocalDate dueDate) {
        this(title, type, priority, assigneeId, estimate, labels, description, startDate, dueDate, null);
    }

    public CreateTaskRequest(String title, TaskType type, TaskPriority priority, Long assigneeId,
                             Integer estimate, List<String> labels, String description) {
        this(title, type, priority, assigneeId, estimate, labels, description, null, null);
    }
    @jakarta.validation.constraints.AssertTrue(message = "Choose assigneeId or assigneeIds, not both")
    public boolean isAssignmentConsistent() {
        return assigneeId == null || assigneeIds == null;
    }
}
