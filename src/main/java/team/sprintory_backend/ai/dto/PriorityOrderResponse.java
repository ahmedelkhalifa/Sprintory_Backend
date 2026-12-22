package team.sprintory_backend.ai.dto;

import team.sprintory_backend.ai.engine.TaskFacts.TaskRef;
import team.sprintory_backend.task.models.TaskPriority;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * The AI order of the top open tasks (docs/ai-docs.md §12.12).
 *
 * @param fallback  why the score order is shown; null when {@code source} is AI
 * @param orderedAt when the model made this order; null for the score order
 */
public record PriorityOrderResponse(Source source, Fallback fallback, Instant orderedAt, LocalDate today,
                                    List<Row> rows) {

    public enum Source { AI, SCORE }

    public enum Fallback { AI_OFF, UNAVAILABLE, BUDGET, FAILED }

    /**
     * @param scorePosition  the task's place in the score order of this list, from 1
     * @param reason         the model's reason; null in the score order
     * @param assumedBlocker a listed task the model assumes must be finished first, with no recorded link
     */
    public record Row(int position, int scorePosition, long taskId, String key, String title, String statusName,
                      List<String> assignees, LocalDate dueDate, int score, TaskPriority currentPriority,
                      TaskPriority suggestedPriority, boolean blocked, String hint, String reason,
                      TaskRef assumedBlocker) { }
}
