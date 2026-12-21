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
import team.sprintory_backend.sprint.dto.StartSprintRequest;
import team.sprintory_backend.sprint.services.SprintService;
import java.time.LocalDate;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class StartSprintAction implements ManagementAction<StartSprintAction.Item, StartSprintAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long sprintId, @ToolParam(required = false) LocalDate startDate,
            @ToolParam(required = false) LocalDate endDate, @ToolParam(required = false) String goal) { }
    private final ManagementSupport support;
    private final SprintService sprints;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "START_SPRINT"; }
    @Override public String name() { return "start_sprint"; }
    @Override public String description() { return "Start a planned Scrum sprint using its goal and dates, optionally supplying missing values. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_SPRINTS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }
    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var s=support.sprint(c,i.sprintId());
        return described(s.name(),s.name(),facts("status",s.status(),"start",s.startDate(),"end",s.endDate(),"goal",s.goal(),
                "tasks",s.taskIds()),support.sprintSource(c,s),null,
                change("status",s.status(),"ACTIVE"),change("start",s.startDate(),
                        i.startDate()==null?s.startDate():i.startDate()),change("end",s.endDate(),
                        i.endDate()==null?s.endDate():i.endDate()),change("goal",s.goal(),i.goal()==null?s.goal():i.goal()),
                        change("selected tasks", null, s.taskIds().size()),
                change("selected points", null, s.selectedPoints()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        return applied(support.sprintSource(c,sprints.start(c.user(),i.sprintId(),
                support.valid(new StartSprintRequest(i.startDate(),i.endDate(),i.goal())))));
    }
}
