package team.sprintory_backend.ai.services;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.ai.engine.PriorityRule.ScoredTask;
import team.sprintory_backend.ai.engine.TaskFacts;
import team.sprintory_backend.ai.engine.TaskFacts.TaskRef;
import team.sprintory_backend.ai.services.PriorityOrderModel.Choice;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** docs/ai-docs.md §12.12: the model's order is kept, except that a recorded blocker always comes first. */
class PriorityOrderServiceTest {

    @Test
    void aTaskWaitsUntilItsListedBlockersArePlaced() {
        // 2 is blocked by 1, which the model put last; 3 is blocked by 9, which is not in the list.
        var byId = Map.of(1L, scored(1, List.of()), 2L, scored(2, List.of(ref(1))), 3L, scored(3, List.of(ref(9))));
        var model = List.of(choice(2), choice(3), choice(1));

        var order = PriorityOrderService.blockersFirst(model, byId);

        assertEquals(List.of(3L, 1L, 2L), order.stream().map(Choice::taskId).toList());
    }

    private static Choice choice(long id) {
        return new Choice(id, "reason", null);
    }

    private static TaskRef ref(long id) {
        return new TaskRef(id, "MOB-" + id, "Task " + id);
    }

    private static ScoredTask scored(long id, List<TaskRef> blockers) {
        TaskFacts task = new TaskFacts(id, "MOB-" + id, "Task " + id, TaskType.TASK, TaskPriority.LOW, "To Do", null,
                LocalDate.of(2026, 12, 22), id, null, null, blockers, List.of());
        return new ScoredTask(task, 0, TaskPriority.LOW, null, null, null);
    }
}
