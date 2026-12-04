package team.sprintory_backend.allocation.dto;

import java.time.LocalDate;

/**
 * A person's task allocations do not fit their project allocation on {@code date}
 * (docs/allocations-docs.md §4.2). Shown in the dialog and after saving; it never blocks a save.
 *
 * @param taskTotal      the person's task allocations in the project on that day
 * @param projectPercent their project allocation on that day; 0 for {@link Code#NO_PROJECT_ALLOCATION}
 */
public record AllocationWarning(Code code, LocalDate date, int taskTotal, int projectPercent) {

    public enum Code {
        /** Task allocations on a day without a project allocation; the first such day. */
        NO_PROJECT_ALLOCATION,
        /** Task allocations above the project allocation; the day with the largest excess. */
        EXCEEDS_PROJECT_ALLOCATION
    }
}
