package team.sprintory_backend.allocation.dto;

import java.time.LocalDate;

/**
 * The Team capacity card on the project Overview (docs/allocations-docs.md §3.7). Only one of the
 * two numbers is set, by {@code scope}; the other is null. PMP-53 adds fields.
 *
 * @param allocatedThisWeek    {@link AllocationScope#ALL}: members with a project allocation here this week
 * @param myAllocationThisWeek {@link AllocationScope#OWN}: the caller's highest project allocation here this week
 */
public record TeamCapacitySummaryResponse(AllocationScope scope, boolean canManage, LocalDate weekStart,
                                          LocalDate weekEnd, Integer allocatedThisWeek,
                                          Integer myAllocationThisWeek) {
}
