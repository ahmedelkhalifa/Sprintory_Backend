package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.NoInput;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.milestone.dto.MilestoneProgress;
import team.sprintory_backend.milestone.models.MilestoneStatus;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.models.ProjectPermission;

import java.time.LocalDate;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ListMilestonesTool implements AiTool<NoInput> {

    record Row(Long milestoneId, String name, LocalDate targetDate, MilestoneStatus status,
               MilestoneProgress progress) { }

    private final MilestoneService milestones;
    private final AiSources sources;

    @Override public String name() { return "list_milestones"; }
    @Override public String label() { return "Listed the milestones"; }
    @Override public String description() {
        return "List this project's milestones (at most 50 exist) with target date, status (for example "
                + "overdue or at risk) and progress of their tasks.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<NoInput> inputType() { return NoInput.class; }

    @Override
    public ToolResult execute(AiToolContext context, NoInput input) {
        var list = milestones.list(context.user(), context.projectId()).milestones();
        return ToolResult.ok(Map.of("milestones", list.stream()
                        .map(m -> new Row(m.id(), m.name(), m.targetDate(), m.status(), m.progress())).toList()),
                list.stream().map(m -> sources.milestone(context, m.id(), m.name())).toList());
    }
}
