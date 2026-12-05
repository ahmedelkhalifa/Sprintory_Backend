package team.sprintory_backend.allocation.dto;

import java.util.List;

/** The Allocations section of a task page (docs/allocations-docs.md §3.6). */
public record TaskAllocationsResponse(AllocationScope scope, boolean canManage, List<AllocationResponse> allocations) {
}
