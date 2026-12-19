package team.sprintory_backend.ai.dto;

import team.sprintory_backend.ai.engine.PriorityRule.ScoredTask;
import team.sprintory_backend.ai.engine.TaskFacts;
import team.sprintory_backend.ai.engine.TaskFacts.TaskRef;
import team.sprintory_backend.ai.models.InsightExplanation;
import team.sprintory_backend.ai.models.SuggestedAction;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;

/**
 * One scored task (docs/ai-docs.md §12.6).
 *
 * @param position   its place in the full suggested order, from 1, whatever the filter
 * @param insightKey null when the suggestion equals the current priority
 */
public record SuggestedPriorityResponse(int position, long taskId, String key, String title, TaskType type,
                                        String statusName, Long sprintId, LocalDate dueDate, int score,
                                        TaskPriority currentPriority, TaskPriority suggestedPriority,
                                        boolean mismatch, boolean blocked, List<TaskRef> blockers, String hint,
                                        InsightExplanation explanation, List<SuggestedAction> suggestedActions,
                                        String insightKey, boolean dismissed) {

    public static SuggestedPriorityResponse of(int position, ScoredTask scored, List<SuggestedAction> actions,
                                               boolean dismissed) {
        TaskFacts task = scored.task();
        boolean mismatch = scored.insight() != null;
        return new SuggestedPriorityResponse(position, task.id(), task.key(), task.title(), task.type(),
                task.statusName(), task.sprintId(), task.dueDate(), scored.score(), task.priority(),
                scored.suggested(), mismatch, !task.blockers().isEmpty(), task.blockers(), scored.hint(),
                scored.explanation(), actions, mismatch ? scored.insight().key() : null, dismissed);
    }
}
