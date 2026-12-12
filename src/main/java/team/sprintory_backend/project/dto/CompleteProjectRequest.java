package team.sprintory_backend.project.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CompleteProjectRequest(@NotNull OpenTasks openTasks, @Size(max = 10000) String lessonsLearned) {
    public enum OpenTasks { LEAVE_OPEN, CLOSE_AS_WONT_DO }
}
