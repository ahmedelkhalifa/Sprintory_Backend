package team.sprintory_backend.ai.agent.tools.read;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.ai.dto.InsightResponse;
import team.sprintory_backend.ai.models.*;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CompactInsightRowsTest {
    @Test void milestoneRetainsZeroPointProgressContextAndOnlySubjectCitation() {
        var subject = new InsightSubject(SubjectType.MILESTONE, 8, "Beta");
        var first = new InsightSource(SourceType.MILESTONE, 8, "Beta", "/workspaces/1/projects/2/milestones/8");
        var second = new InsightSource(SourceType.TASK, 9, "Task", "/workspaces/1/projects/2/tasks/9");
        var explanation = new InsightExplanation(List.of(
                new InsightFactor("Actual progress (%)", 20, 0, 0),
                new InsightFactor("Expected progress (%)", 60, 0, 0),
                new InsightFactor("Progress gap (percentage points)", 40, 1, 40),
                new InsightFactor("High-risk linked tasks", 0, 1, 0)), List.of(first, second), "delay-risk-v1");
        var response = new InsightResponse("unused", InsightType.DELAY_RISK, InsightSeverity.WARNING,
                40, "Milestone at risk", subject, explanation, List.of(), false);
        var result = ListInsightsTool.compact(List.of(response));
        var data = (Map<?, ?>) result.data();
        var row = (ListInsightsTool.Row) ((List<?>) data.get("insights")).get(0);
        assertEquals(List.of("Actual progress (%)", "Expected progress (%)", "Progress gap (percentage points)",
                "High-risk linked tasks"), row.reasons().stream().map(ListInsightsTool.Reason::factor).toList());
        assertEquals(List.of(first), result.sources());
        assertEquals(false, data.get("truncated"));
    }
}
