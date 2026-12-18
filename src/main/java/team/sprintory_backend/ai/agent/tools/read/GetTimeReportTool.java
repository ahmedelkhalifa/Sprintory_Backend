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
import team.sprintory_backend.timelog.dto.TimeReportFilter;
import team.sprintory_backend.timelog.services.TimeReportService;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GetTimeReportTool implements AiTool<GetTimeReportTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "First day (YYYY-MM-DD); default 13 days before to")
            LocalDate from,
            @ToolParam(required = false, description = "Last day (YYYY-MM-DD); default today")
            LocalDate to,
            @ToolParam(required = false, description = "Only time logged by this user id, from find_member")
            @Positive Long userId,
            @ToolParam(required = false, description = "Only time on this task id")
            @Positive Long taskId,
            @ToolParam(required = false, description = "Only tasks of this sprint id")
            @Positive Long sprintId) { }

    private final TimeReportService reports;
    private final AiSources sources;

    @Override public String name() { return "get_time_report"; }
    @Override public String label() { return "Read the time report"; }
    @Override public String description() {
        return "Read logged time in minutes: the total, per person, per task and per day. People without the "
                + "right to see everyone's time get only their own.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        // Totals only: one entry is the smallest page, and entries (with their personal notes) are not sent.
        var report = reports.forProject(context.user(), context.projectId(), new TimeReportFilter(input.userId(),
                input.taskId(), input.sprintId(), null, null, input.from(), input.to(), 0, 1));
        var byTask = report.byTask().stream().limit(ToolResult.MAX_ITEMS).toList();
        var byDay = report.byDay().stream().limit(ToolResult.MAX_ITEMS).toList();
        return ToolResult.ok(Map.of("from", report.from(), "to", report.to(), "everyone", report.canViewAll(),
                        "totalMinutes", report.totalMinutes(), "byUser", report.byUser(), "byTask", byTask,
                        "byDay", byDay, "truncated", report.byTask().size() > byTask.size()
                                || report.byDay().size() > byDay.size()),
                byTask.stream().map(t -> sources.task(context, t.taskId(), t.taskKey() + " " + t.taskTitle())).toList());
    }
}
