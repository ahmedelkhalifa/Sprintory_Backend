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
import team.sprintory_backend.allocation.dto.AllocationUpdateRequest;
import team.sprintory_backend.allocation.services.AllocationService;
import java.time.LocalDate;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class EditAllocationAction implements ManagementAction<EditAllocationAction.Item, EditAllocationAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long allocationId, @NotNull @Min(1) @Max(100) Integer percent,
            @NotNull LocalDate startDate, @ToolParam(required = false) LocalDate endDate,
            @ToolParam(required = false) String note) { }
    private final ManagementSupport support;
    private final AllocationService allocations;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "EDIT_ALLOCATION"; }
    @Override public String name() { return "edit_allocation"; }
    @Override public String description() { return "Edit an allocation id from list_project_allocations. Supply complete new dates, percentage and note (omit optional fields to clear). Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.ALLOCATION_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var old=support.allocation(c,i.allocationId());
        var load=allocations.load(c.user(),c.projectId(),old.user().id(),i.startDate(),i.endDate(),i.percent(),
                old.task()==null?null:old.task().id(),old.id());
        return described(old.user().name(),"Allocation "+old.id(),facts("percent",old.percent(),"start",old.startDate(),
                "end",old.endDate(),"note",old.note(),"load",load),support.project(c,"Allocations"),null,
                change("allocation %",old.percent(),i.percent()),change("start",old.startDate(),i.startDate()),change("end",
                old.endDate(),i.endDate()),change("note",old.note(),i.note()),change("peak load",null,
                load.total()+"% on "+load.peakDate()),change("warnings",null,load.warnings()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.allocation(c,i.allocationId());
        var result=allocations.update(c.user(),i.allocationId(),support.valid(new AllocationUpdateRequest(i.percent(),
                i.startDate(),i.endDate(),i.note())));
        return new Applied(support.project(c,"Allocations"),result.warnings().isEmpty()?null:result.warnings().toString());
    }
}
