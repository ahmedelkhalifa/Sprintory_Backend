package team.sprintory_backend.allocation.dto;

/** Whose allocations the caller sees (docs/allocations-docs.md §1). */
public enum AllocationScope {
    /** Everyone's: {@code ALLOCATION_VIEW_ALL} or {@code ALLOCATION_MANAGE}. */
    ALL,
    /** Only their own ("My allocations"): {@code ALLOCATION_VIEW_OWN}. */
    OWN
}
