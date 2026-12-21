package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.*;
import team.sprintory_backend.common.richtext.RichTextParser;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.retro.services.RetroService;
import team.sprintory_backend.sprint.services.SprintService;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GetRetrospectiveTool implements AiTool<GetRetrospectiveTool.Input> {
    public record Input(@NotNull @Positive Long sprintId) { }
    public record Card(Long itemId, String column, String body) { }
    private final SprintService sprints;
    private final RetroService retros;
    private final RichTextParser richText;
    private final AiSources sources;

    @Override public String name() { return "get_retrospective"; }
    @Override public String label() { return "Read a retrospective"; }
    @Override public String description() { return "Find a sprint's existing retrospective id, state and card ids. Use the sprint id from list_sprints."; }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public ToolResult execute(AiToolContext c, Input i) {
        var sprint = GetSprintTool.inProject(sprints, c, i.sprintId());
        if (sprint.retroId() == null) throw new ResourceNotFoundException("Retrospective not found.");
        var retro = retros.get(c.user(), sprint.retroId());
        var cards = retro.items().stream().limit(ToolResult.MAX_ITEMS)
                .map(card -> new Card(card.id(), card.column().name(), richText.plainTextOf(card.body()))).toList();
        return ToolResult.ok(Map.of("retroId", retro.id(), "status", retro.status(), "cards", cards,
                "truncated", retro.items().size() > ToolResult.MAX_ITEMS),
                List.of(sources.sprint(c, sprint.id(), sprint.name())));
    }
}
