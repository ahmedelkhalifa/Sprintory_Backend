package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.allocation.dto.AllocationRequest;
import team.sprintory_backend.allocation.services.AllocationService;
import java.time.LocalDate;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class CreateAllocationAction implements ManagementAction<CreateAllocationAction.Item, CreateAllocationAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long userId, @ToolParam(required = false) Long taskId,
            @NotNull @Min(1) @Max(100) Integer percent, @NotNull LocalDate startDate,
            @ToolParam(required = false) LocalDate endDate, @ToolParam(required = false) String note) { }
    private final ManagementSupport support;
    private final AllocationService allocations;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "CREATE_ALLOCATION"; }
    @Override public String name() { return "create_allocation"; }
    @Override public String description() { return "Create a project allocation or task allocation for a member. Supply percentage and dates. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.ALLOCATION_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var name=support.workspaceMember(c,i.userId());
        if(i.taskId()!=null) support.task(c,i.taskId());
        var load=allocations.load(c.user(),c.projectId(),i.userId(),i.startDate(),i.endDate(),i.percent(),i.taskId(),null);
        return described(name, "New allocation for " + i.userId() + " / " + i.taskId() + " / " + i.startDate(),
                facts("load",load),support.project(c,"Allocations"),null,change("person",null,name),change("task",null,
                        i.taskId()==null?"Project":support.task(c,i.taskId()).getKey()),change("allocation %",null,
                        i.percent()),change("start",null,i.startDate()),change("end",null,i.endDate()),change("note",null,
                        i.note()),change("peak load",null,load.total()+"% on "+load.peakDate()),change("warnings",null,
                        load.warnings()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        var result=allocations.create(c.user(),c.projectId(),support.valid(new AllocationRequest(i.userId(),i.taskId(),
                i.percent(),i.startDate(),i.endDate(),i.note())));
        return new Applied(support.project(c,"Allocations"),result.warnings().isEmpty()?null:result.warnings().toString());
    }
}
