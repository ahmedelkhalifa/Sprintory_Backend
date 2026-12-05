package team.sprintory_backend.allocation.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * The dialog's live check (docs/allocations-docs.md §3.5): the person's load as if the planned
 * allocation were saved. {@code thisProject}, {@code otherProjects} and {@code total} are the values
 * on {@code peakDate}, the first day of the period with the highest total. Other projects are
 * never named.
 */
public record AllocationLoadResponse(Long userId, LocalDate startDate, LocalDate endDate, LocalDate peakDate,
                                     int thisProject, int otherProjects, int total,
                                     List<AllocationWarning> warnings) {
}
