package team.sprintory_backend.ai.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import team.sprintory_backend.task.models.TaskPriority;

/** A suggested action of an insight, sent back as it was returned (docs/ai-docs.md §15.6). */
public record CreateProposalRequest(@NotBlank String type, @NotNull Parameters parameters) {

    /** The parameters of the action types that can be applied; each type uses some of them. */
    public record Parameters(Long taskId, TaskPriority priority, Long assigneeId, String position) {
        public Parameters(Long taskId, TaskPriority priority, Long assigneeId) {
            this(taskId, priority, assigneeId, null);
        }
    }
}
