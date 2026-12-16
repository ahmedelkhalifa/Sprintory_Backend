package team.sprintory_backend.slack.dto;

import team.sprintory_backend.slack.models.SlackEventKind;

public record SlackSwitches(boolean sprintEvents, boolean taskDone, boolean projectLifecycle,
    boolean taskCreatedAssigned, boolean includeSubtasks, boolean fileSync) {
    public SlackSwitches(boolean sprintEvents, boolean taskDone, boolean projectLifecycle,
        boolean taskCreatedAssigned, boolean includeSubtasks) {
        this(sprintEvents, taskDone, projectLifecycle, taskCreatedAssigned, includeSubtasks, false);
    }

    public boolean allows(SlackEventKind kind, boolean subtask) {
        return (!subtask || includeSubtasks) && switch (kind) {
            case SPRINT -> sprintEvents;
            case TASK_DONE -> taskDone;
            case LIFECYCLE -> projectLifecycle;
            case TASK_CREATED_ASSIGNED -> taskCreatedAssigned;
        };
    }
}
