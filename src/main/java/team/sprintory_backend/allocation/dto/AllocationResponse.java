package team.sprintory_backend.allocation.dto;

import team.sprintory_backend.allocation.models.Allocation;
import team.sprintory_backend.common.dto.UserRef;
import team.sprintory_backend.task.models.Task;

import java.time.LocalDate;

/** One allocation (docs/allocations-docs.md §2). {@code task} null = a project allocation. */
public record AllocationResponse(Long id, Long projectId, UserRef user, TaskRef task, int percent,
                                 LocalDate startDate, LocalDate endDate, String note) {

    public record TaskRef(Long id, String key, String title) {
    }

    /** Callers load the allocation's live task, if any; a deleted one would fail to load. */
    public static AllocationResponse of(Allocation allocation) {
        Task task = allocation.getTask();
        return new AllocationResponse(allocation.getId(), allocation.getProject().getId(),
                UserRef.of(allocation.getUser()),
                task == null ? null : new TaskRef(task.getId(), task.getKey(), task.getTitle()),
                allocation.getPercent(), allocation.getStartDate(), allocation.getEndDate(), allocation.getNote());
    }
}
