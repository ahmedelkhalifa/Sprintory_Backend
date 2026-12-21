package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.timelog.services.TimeEntryService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class DeleteTimeAction implements ManagementAction<DeleteTimeAction.Item, DeleteTimeAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long taskId, @NotNull @Positive Long entryId) { }
    private final ManagementSupport support;
    private final TimeEntryService time;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "DELETE_TIME"; }
    @Override public String name() { return "delete_time"; }
    @Override public String description() { return "Delete the asking user's own time entry only, from list_own_time_entries. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.LOG_TIME; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }
    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var e=support.entry(c,i.taskId(),i.entryId());
        var t=support.task(c,i.taskId());
        return described(t.getKey()+" time entry "+e.id(),"Entry "+e.id(),facts("date",e.workDate(),"minutes",e.minutes(),
                "note",e.note()),support.taskSource(c,t),null,change("entry",e.workDate()+" / "+e.minutes()+" min","Deleted"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.entry(c,i.taskId(),i.entryId());
        time.delete(c.user(),i.entryId());
        return applied(support.taskSource(c,support.task(c,i.taskId())));
    }
}
