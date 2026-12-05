package team.sprintory_backend.allocation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import team.sprintory_backend.allocation.models.Allocation;

import java.time.LocalDate;

/**
 * Create an allocation (docs/allocations-docs.md §3.2). {@code taskId} null = a project
 * allocation; {@code endDate} null = until further notice. The note is trimmed before validation,
 * and a blank note is none.
 */
public record AllocationRequest(
        @NotNull Long userId,
        Long taskId,
        @NotNull @Min(1) @Max(100) Integer percent,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @Size(max = Allocation.NOTE_MAX) String note
) {
    public AllocationRequest {
        note = note == null || note.isBlank() ? null : note.trim();
    }
}
