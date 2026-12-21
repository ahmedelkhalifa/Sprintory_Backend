# Workload monitoring

Workload is derived from allocations, not time entries or task estimates. WorkloadService.scope enforces project membership and returns ALL or OWN as allowed; PM, PO and SM have team-wide workload, other eligible members have own workload only. A workspace admin without membership does not gain access to this view merely from allocation management. Viewers do not have workload permissions.

The query includes current eligible members, live project-level allocations and active projects across the workspace, never exposes another project's identity. Task-level allocations are not double-counted. AllocationLoad calculates peaks using date-span sweep lines; warning ranges merge consecutive overloaded days. Capacity summaries independently describe workload scope. Reports of historical workload have different eligibility and include past spans before closure. Keep both consumers on the same core calculator.

AI workload facts, allocation recommendations and health signals must follow workload scope before reading or scoring them. Hidden contributions must be absent, not a redacted number that still affects a visible score.

## Implementation reference

- REST: [Allocations and workload](reference/api/allocations-and-workload.md).
- [allocation DTOs and enums](reference/dto/allocation.md).
- [WorkloadService](../src/main/java/team/sprintory_backend/allocation/services/WorkloadService.java).
- [AllocationLoad](../src/main/java/team/sprintory_backend/allocation/services/AllocationLoad.java).
- [AllocationRepository](../src/main/java/team/sprintory_backend/allocation/repositories/AllocationRepository.java).
- Related: [allocations-docs](allocations-docs.md), [reports-docs](reports-docs.md), [ai-docs](ai-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
