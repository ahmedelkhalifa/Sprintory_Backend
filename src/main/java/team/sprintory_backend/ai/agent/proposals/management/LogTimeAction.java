package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.timelog.dto.TimeEntryRequest;
import team.sprintory_backend.timelog.services.TimeEntryService;
import java.time.LocalDate;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class LogTimeAction implements ManagementAction<LogTimeAction.Item, LogTimeAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long taskId, @NotNull LocalDate workDate, @NotNull @Positive Integer minutes,
            @ToolParam(required = false) String note) { }
    private final ManagementSupport support;
    private final TimeEntryService time;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "LOG_TIME"; }
    @Override public String name() { return "log_time"; }
    @Override public String description() { return "Log only the asking user's own time. Convert hours to minutes and resolve today to its date. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.LOG_TIME; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var task=support.task(c,i.taskId());
        return creation(task.getKey(),support.taskSource(c,task),change("date",null,i.workDate()),change("minutes",null,
                i.minutes()),change("note",null,i.note()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.task(c,i.taskId());
        time.create(c.user(),i.taskId(),new TimeEntryRequest(i.workDate(),i.minutes(),i.note()));
        return applied(support.taskSource(c,support.task(c,i.taskId())));
    }
}
