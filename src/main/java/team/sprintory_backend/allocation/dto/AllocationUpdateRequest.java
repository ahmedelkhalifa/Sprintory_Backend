package team.sprintory_backend.allocation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import team.sprintory_backend.allocation.models.Allocation;

import java.time.LocalDate;

/**
 * Edit an allocation (docs/allocations-docs.md §3.3): replaces all four fields, so a missing
 * {@code endDate} or {@code note} clears it. The person and the task never change.
 */
public record AllocationUpdateRequest(
        @NotNull @Min(1) @Max(100) Integer percent,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @Size(max = Allocation.NOTE_MAX) String note
) {
    public AllocationUpdateRequest {
        note = note == null || note.isBlank() ? null : note.trim();
    }
}
