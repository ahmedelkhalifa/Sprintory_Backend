package team.sprintory_backend.ai.agent.proposals;

import team.sprintory_backend.dependency.exceptions.DependencyConflict;
import team.sprintory_backend.exceptionHandler.ErrorCode;
import team.sprintory_backend.schedule.exceptions.ScheduleConflictConfirmationException;
import team.sprintory_backend.task.exceptions.OpenSubtasksConfirmationRequiredException;

/** A warning the user must tick on the card before Apply (docs/ai-docs.md §15.3). */
public enum ConfirmationType {

    EARLY_SPRINT_CLOSE("The sprint has not reached its end date. Close it early anyway."),
    OPEN_SUBTASKS("Some subtasks are still open. Complete the parent task anyway."),
    BLOCKED_TASK("A task has an open blocker. Move it anyway."),
    SCHEDULE_CONFLICT("The new dates create a schedule conflict. Save them anyway.");

    private final String message;

    ConfirmationType(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

    /** The confirmation a service asks for with this exception; null when it is another problem. */
    static ConfirmationType requiredBy(RuntimeException e) {
        if (e instanceof team.sprintory_backend.sprint.exceptions.EarlyCloseConfirmationRequiredException) return EARLY_SPRINT_CLOSE;
        if (e instanceof OpenSubtasksConfirmationRequiredException) return OPEN_SUBTASKS;
        if (e instanceof ScheduleConflictConfirmationException) return SCHEDULE_CONFLICT;
        if (e instanceof DependencyConflict conflict
                && conflict.code() == ErrorCode.BLOCKED_TASK_CONFIRMATION_REQUIRED) return BLOCKED_TASK;
        return null;
    }
}
