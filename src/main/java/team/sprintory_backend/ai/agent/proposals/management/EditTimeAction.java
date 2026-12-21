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
public class EditTimeAction implements ManagementAction<EditTimeAction.Item, EditTimeAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long taskId, @NotNull @Positive Long entryId, @NotNull LocalDate workDate,
            @NotNull @Positive Integer minutes, @ToolParam(required = false) String note) { }
    private final ManagementSupport support;
    private final TimeEntryService time;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "EDIT_TIME"; }
    @Override public String name() { return "edit_time"; }
    @Override public String description() { return "Edit the asking user's own time entry using list_own_time_entries. Supply all new values, including the note or omit it to clear. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.LOG_TIME; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var e=support.entry(c,i.taskId(),i.entryId());
        var t=support.task(c,i.taskId());
        return described(t.getKey()+" time entry "+e.id(),"Entry "+e.id(),facts("date",e.workDate(),"minutes",e.minutes(),
                "note",e.note()),support.taskSource(c,t),null,change("date",e.workDate(),i.workDate()),change("minutes",
                e.minutes(),i.minutes()),change("note",e.note(),i.note()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.entry(c,i.taskId(),i.entryId());
        time.update(c.user(),i.entryId(),new TimeEntryRequest(i.workDate(),i.minutes(),i.note()));
        return applied(support.taskSource(c,support.task(c,i.taskId())));
    }
}
