package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.Choice;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.InputField;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.sprint.dto.CompleteSprintRequest;
import team.sprintory_backend.sprint.models.SprintGoalAchieved;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class CloseSprintAction implements ManagementAction<CloseSprintAction.Item, CloseSprintAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long sprintId, @ToolParam(required = false) SprintGoalAchieved goalAchieved,
            @ToolParam(required = false) String goalNote, @ToolParam(required = false) Long carryOverSprintId,
            @ToolParam(required = false) Boolean toBacklog) { }
    private final ManagementSupport support;
    private final SprintService sprints;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "CLOSE_SPRINT"; }
    @Override public String name() { return "close_sprint"; }
    @Override public String description() { return "Close the active sprint. Supply goal outcome and carry-over destination only when the user specified them. Set toBacklog=true for an explicit backlog choice; otherwise the card asks for missing choices. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_SPRINTS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }
    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var sprint = support.sprint(c, i.sprintId());
        var close = sprints.closePreview(c.user(), i.sprintId());
        if (Boolean.TRUE.equals(i.toBacklog()) && i.carryOverSprintId() != null) {
            throw new BadRequestException("Choose one carry-over destination.");
        }
        List<InputField> inputs = new ArrayList<>();
        if (i.goalAchieved() == null) {
            inputs.add(select("goalAchieved", "Sprint goal achieved?", List.of(
                    new Choice("YES", "Yes"), new Choice("PARTIALLY", "Partially"), new Choice("NO", "No"))));
        }
        String destination;
        if (i.carryOverSprintId() != null) {
            destination = support.sprint(c, i.carryOverSprintId()).name();
        } else if (Boolean.TRUE.equals(i.toBacklog())) {
            destination = "Backlog";
        } else {
            List<Choice> options = new ArrayList<>();
            options.add(new Choice("BACKLOG", "Backlog"));
            close.plannedSprints().forEach(s -> options.add(new Choice(s.id().toString(), s.name())));
            inputs.add(select("destination", "Destination for unfinished work", options));
            destination = "Choose on card";
        }
        var item = described(sprint.name(), sprint.name(), facts("status", sprint.status(), "goal", sprint.goal(),
                "end", sprint.endDate(), "unfinished", close.unfinished().stream()
                        .map(x -> x.taskId()+":"+x.statusName()+":"+x.estimate()+":"+x.openSubtasks()).toList(),
                "done", close.doneCount(), "donePoints", close.donePoints(),
                "planned", close.plannedSprints()), support.sprintSource(c, sprint), null,
                change("status", sprint.status(), "COMPLETED"),
                change("goal achieved", null, i.goalAchieved() == null ? "Choose on card" : i.goalAchieved()),
                change("goal note", null, i.goalNote()), change("unfinished tasks", close.unfinishedCount(), destination),
                change("unfinished points", null, close.unfinishedPoints()));
        return withInputs(item, inputs);
    }

    @Override public Set<ConfirmationType> draftConfirmations(AiToolContext c, Item i) {
        return sprints.closePreview(c.user(), i.sprintId()).endsEarly()
                ? Set.of(ConfirmationType.EARLY_SPRINT_CLOSE) : Set.of();
    }

    @Override public Item resolveInputs(Item i, Map<String, String> inputs) {
        SprintGoalAchieved goal = i.goalAchieved() == null
                ? SprintGoalAchieved.valueOf(inputs.get("goalAchieved")) : i.goalAchieved();
        String destination = inputs.get("destination");
        Long sprintId = destination == null ? i.carryOverSprintId()
                : "BACKLOG".equals(destination) ? null : Long.valueOf(destination);
        return new Item(i.sprintId(), goal, i.goalNote(), sprintId, sprintId == null);
    }

    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        var result=sprints.complete(c.user(),i.sprintId(),support.valid(new CompleteSprintRequest(i.carryOverSprintId(),
                false,i.goalAchieved(),i.goalNote(),confirmed.contains(ConfirmationType.EARLY_SPRINT_CLOSE))));
        return applied(support.sprintSource(c,result.sprint()));
    }
}
