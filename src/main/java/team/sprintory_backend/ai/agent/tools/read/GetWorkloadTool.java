package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.allocation.services.WorkloadService;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GetWorkloadTool implements AiTool<GetWorkloadTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "First day (YYYY-MM-DD); give both from and to, or neither for the next 8 weeks")
            LocalDate from,
            @ToolParam(required = false, description = "Last day (YYYY-MM-DD)")
            LocalDate to) { }

    private final WorkloadService workload;
    private final AiSources sources;

    @Override public String name() { return "get_workload"; }
    @Override public String label() { return "Read the workload"; }
    @Override public String description() {
        return "Read people's allocation per week as a percentage (this project, their other projects, total, "
                + "and a level such as OVERALLOCATED), their open task counts, and overallocation warnings. "
                + "Some roles see only their own workload.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.ALLOCATION_VIEW_OWN; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        var response = workload.workload(context.user(), context.projectId(), "week", input.from(), input.to());
        var people = response.people().stream().limit(ToolResult.MAX_ITEMS).toList();
        return ToolResult.ok(Map.of("scope", response.scope(), "from", response.from(), "to", response.to(),
                        "people", people, "warnings", response.warnings().stream().limit(ToolResult.MAX_ITEMS).toList(),
                        "truncated", response.people().size() > people.size()),
                List.of(sources.project(context, SourceType.WORKLOAD, "Workload")));
    }
}
