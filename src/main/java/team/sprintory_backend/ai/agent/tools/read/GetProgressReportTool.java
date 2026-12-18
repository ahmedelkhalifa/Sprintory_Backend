package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.Positive;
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
import team.sprintory_backend.report.services.ProgressReportService;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class GetProgressReportTool implements AiTool<GetProgressReportTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "Trend start (YYYY-MM-DD); give both from and to, or neither for the default range")
            LocalDate from,
            @ToolParam(required = false, description = "Trend end (YYYY-MM-DD)")
            LocalDate to,
            @ToolParam(required = false, description = "Only tasks of this sprint id")
            @Positive Long sprintId,
            @ToolParam(required = false, description = "Only tasks of this milestone id")
            @Positive Long milestoneId) { }

    private final ProgressReportService reports;
    private final AiSources sources;

    @Override public String name() { return "get_progress_report"; }
    @Override public String label() { return "Read the progress report"; }
    @Override public String description() {
        return "Read the Progress report: percent complete, tasks and points by status, type, priority and "
                + "assignee, milestones, risks (overdue, blocked, schedule conflicts) and a weekly completion trend.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        var report = reports.progress(context.user(), context.projectId(), input.from(), input.to(),
                input.sprintId(), input.milestoneId());
        return ToolResult.ok(report, List.of(sources.project(context, SourceType.REPORT, "Progress report")));
    }
}
