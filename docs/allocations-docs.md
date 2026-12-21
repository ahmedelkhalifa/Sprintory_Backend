# Resource allocations

Allocations represent a person's date span and share of capacity at project or task level. ALLOCATION_MANAGE (PM or workspace admin) is required for write/load checks. ALLOCATION_VIEW_ALL or ALLOCATION_MANAGE grants project-wide allocation reads; ALLOCATION_VIEW_OWN grants own reads. Only members with ALLOCATION_VIEW_OWN are assignable; a Viewer does not get allocations. Read/write scope differs from workload, so do not equate the two.

The mutation takes a project row lock before checking overlapping spans. A native query does not inherit JPA soft-delete filters; allocation queries must also exclude rows for deleted tasks. AllocationLoad combines project allocation percentages over inclusive spans; task shares belong within the project share and must not be added again to the total. Workspace-level aggregate includes active projects only. It returns warnings rather than silently changing the requested allocation.

When someone leaves or loses allocation eligibility, existing allocations end today or future allocations are deleted by the shared cleanup repository methods. Maintain locks, audit and AllocationChanged on real writes. Use the load preview before applying and handle normal warnings/errors.

## Implementation reference

- REST: [Allocations and workload](reference/api/allocations-and-workload.md).
- [allocation DTOs and enums](reference/dto/allocation.md).
- [AllocationService](../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java).
- [AllocationLoad](../src/main/java/team/sprintory_backend/allocation/services/AllocationLoad.java).
- [AllocationRepository](../src/main/java/team/sprintory_backend/allocation/repositories/AllocationRepository.java).
- Related: [workload-docs](workload-docs.md), [reports-docs](reports-docs.md), [roles-docs](roles-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
