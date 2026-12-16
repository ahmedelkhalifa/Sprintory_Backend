package team.sprintory_backend.task.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import team.sprintory_backend.task.api.TaskHistoryOrder;
import team.sprintory_backend.task.api.TaskListOrder;
import team.sprintory_backend.task.api.TaskSearchFilters;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.dto.MoveTaskRequest;
import team.sprintory_backend.task.dto.ReorderBacklogRequest;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.dto.TaskHistoryEntryResponse;
import team.sprintory_backend.task.dto.UpdateTaskRequest;
import team.sprintory_backend.task.services.TaskApiService;

import java.util.List;

/** PMP-105: REST shape and validation; actual persistence belongs to PMP-104. */
@Tag(name = "Tasks")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/tasks")
@RequiredArgsConstructor
public class TaskController {
    private final TaskApiService taskApiService;

    @Operation(summary = "Create a task (not Viewers)")
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping
    public ResponseEntity<TaskResponse> create(@AuthenticationPrincipal AppUserDetails principal,
                                               @PathVariable Long projectId,
                                               @Valid @RequestBody CreateTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskApiService.create(principal.getUser(), projectId, request));
    }

    @Operation(summary = "List, search and filter top-level tasks")
    @GetMapping
    public PageResponse<TaskResponse> list(@AuthenticationPrincipal AppUserDetails principal,
                                           @PathVariable Long projectId,
                                           @RequestParam(required = false) String q,
                                           @RequestParam(required = false) String type,
                                           @RequestParam(required = false) String priority,
                                           @RequestParam(required = false) Long statusId,
                                           @RequestParam(required = false) Long assigneeId,
                                           @RequestParam(required = false) String label,
                                           @RequestParam(required = false) Long sprintId,
                                           @RequestParam(required = false) Boolean noSprint,
                                           @RequestParam(required = false) Boolean blockedOnly,
                                           @RequestParam(required = false) Long milestoneId,
                                           @RequestParam(required = false) Boolean noMilestone,
                                           @RequestParam(required = false) List<Long> assigneeIds,
                                           @RequestParam(required = false) Boolean includeSubtaskAssignees,
                                           @RequestParam(required = false) Boolean overdueOnly,
                                           @RequestParam(required = false) String order,
                                           Pageable pageable) {
        TaskSearchFilters filters = new TaskSearchFilters(q, type, priority,
                statusId, assigneeId, label, sprintId, noSprint, blockedOnly, milestoneId, noMilestone,
                assigneeIds, includeSubtaskAssignees, overdueOnly);
        return taskApiService.list(principal.getUser(), projectId, filters, TaskListOrder.fromQuery(order),
                Pageables.withoutSort(pageable));
    }

    @Operation(summary = "Get a task")
    @GetMapping("/{taskId}")
    public TaskResponse get(@AuthenticationPrincipal AppUserDetails principal,
                            @PathVariable Long projectId, @PathVariable Long taskId) {
        return taskApiService.get(principal.getUser(), projectId, taskId);
    }

    @Operation(summary = "Change a task (not Viewers)", description = """
            New dates that give the task a schedule conflict it does not have yet answer \
            409 SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED with the conflicts and save nothing; \
            retry with confirmScheduleConflict: true, keeping confirmBlocked / confirmOpenSubtasks \
            if already confirmed. See docs/schedule-docs.md §5.""")
    @PatchMapping("/{taskId}")
    public TaskResponse update(@AuthenticationPrincipal AppUserDetails principal,
                               @PathVariable Long projectId, @PathVariable Long taskId,
                               @Valid @RequestBody UpdateTaskRequest request) {
        return taskApiService.update(principal.getUser(), projectId, taskId, request);
    }

    /** Drag on the board: column and place in it ({@code afterTaskId} null = first). */
    @Operation(summary = "Move a task on the board (not Viewers)")
    @PutMapping("/{taskId}/position")
    public TaskResponse moveOnBoard(@AuthenticationPrincipal AppUserDetails principal,
                                    @PathVariable Long projectId, @PathVariable Long taskId,
                                    @Valid @RequestBody MoveTaskRequest request) {
        return taskApiService.moveOnBoard(principal.getUser(), projectId, taskId, request);
    }

    /** Drag in the Scrum backlog ({@code afterTaskId} null = first). */
    @Operation(summary = "Move a task in the Scrum backlog (Product Owner)")
    @PutMapping("/{taskId}/backlog-rank")
    public TaskResponse moveInBacklog(@AuthenticationPrincipal AppUserDetails principal,
                                      @PathVariable Long projectId, @PathVariable Long taskId,
                                      @Valid @RequestBody ReorderBacklogRequest request) {
        return taskApiService.moveInBacklog(principal.getUser(), projectId, taskId, request);
    }

    /** The task's activity feed, paged; {@code ?order=newest} (default) or {@code oldest} (docs/task-history-docs.md §2). */
    @Operation(summary = "List the history of a task, newest or oldest first")
    @GetMapping("/{taskId}/history")
    public PageResponse<TaskHistoryEntryResponse> history(@AuthenticationPrincipal AppUserDetails principal,
                                                          @PathVariable Long projectId, @PathVariable Long taskId,
                                                          @RequestParam(required = false) String order,
                                                          Pageable pageable) {
        return taskApiService.history(principal.getUser(), projectId, taskId, TaskHistoryOrder.fromQuery(order),
                Pageables.withoutSort(pageable));
    }

    @Operation(summary = "Restore a deleted task (not Viewers)")
    @PostMapping("/{taskId}/restore")
    public TaskResponse restore(@AuthenticationPrincipal AppUserDetails principal,
                                @PathVariable Long projectId, @PathVariable Long taskId) {
        return taskApiService.restore(principal.getUser(), projectId, taskId);
    }

    @Operation(summary = "Delete a task and its subtasks (not Viewers)")
    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long projectId, @PathVariable Long taskId) {
        taskApiService.delete(principal.getUser(), projectId, taskId);
        return ResponseEntity.noContent().build();
    }
}
