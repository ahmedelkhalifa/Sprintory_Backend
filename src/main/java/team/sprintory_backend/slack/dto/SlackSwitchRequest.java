package team.sprintory_backend.slack.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotNull;

public final class SlackSwitchRequest {
    @NotNull
    public Boolean sprintEvents;
    @NotNull
    public Boolean taskDone;
    @NotNull
    public Boolean projectLifecycle;
    @NotNull
    public Boolean taskCreatedAssigned;
    @NotNull
    public Boolean includeSubtasks;
    private Boolean fileSync;

    public Boolean getFileSync() {
        return fileSync;
    }
    // Missing preserves the previous switch. Explicit JSON null is invalid.
    @JsonSetter(nulls = Nulls.FAIL)
    public void setFileSync(Boolean fileSync) {
        this.fileSync = fileSync;
    }
}
