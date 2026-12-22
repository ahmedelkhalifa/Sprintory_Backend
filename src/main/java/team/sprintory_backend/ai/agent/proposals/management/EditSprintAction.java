package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.sprint.dto.SprintRequest;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.services.SprintService;
import java.time.LocalDate;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class EditSprintAction implements ManagementAction<EditSprintAction.Item, EditSprintAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long sprintId, @ToolParam(required = false) String name,
            @ToolParam(required = false) String goal, @ToolParam(required = false) LocalDate startDate,
            @ToolParam(required = false) LocalDate endDate, @ToolParam(required = false) Integer capacity,
            @ToolParam(required = false) Boolean clearCapacity) { }
    private final ManagementSupport support;
    private final SprintService sprints;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "EDIT_SPRINT"; }
    @Override public String name() { return "edit_sprint"; }
    @Override public String description() { return "Edit a planned sprint or set its capacity. Omit unchanged fields. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_SPRINTS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var s=support.sprint(c,i.sprintId());
        if (s.status() != SprintStatus.PLANNED
                && (i.name() != null || i.goal() != null || i.startDate() != null || i.endDate() != null)) {
            throw new BadRequestException("Only a planned sprint can be edited here.");
        }
        return described(s.name(),s.name(),facts("name",s.name(),"goal",s.goal(),"start",s.startDate(),"end",s.endDate(),
                "capacity",s.capacity(),"status",s.status()),support.sprintSource(c,s),null,
                change("name",s.name(),i.name()==null?s.name():i.name()),change("goal",s.goal(),
                        i.goal()==null?s.goal():i.goal()),change("start",s.startDate(),
                        i.startDate()==null?s.startDate():i.startDate()),change("end",s.endDate(),
                        i.endDate()==null?s.endDate():i.endDate()),change("capacity",s.capacity(),
                        Boolean.TRUE.equals(i.clearCapacity())?null:i.capacity()==null?s.capacity():i.capacity()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        var s=sprints.update(c.user(),i.sprintId(),support.valid(new SprintRequest(i.name(),i.goal(),i.capacity(),
                i.startDate(),i.endDate(),i.clearCapacity())));
        return applied(support.sprintSource(c,s));
    }
}
