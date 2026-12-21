# Project health dashboard

Health is a computed overview, not a stored model and not the AI delay risk detector. The single-project endpoint and workspace batch compute the same label for the caller. Workspace batch is limited to 100 IDs and omits inaccessible projects.

For active projects, AT_RISK means any overdue milestone or an active sprint whose burndown is BEHIND. Otherwise any overdue task, schedule conflict or visible overallocation makes NEEDS_ATTENTION; no signals = HEALTHY. COMPLETED/ARCHIVED return their lifecycle label and no live signals. Workload from other people is included only with ALL scope: hidden workload is null and cannot affect a visible label.

Signals reuse overdue task count, schedule conflict, milestone, workload and active-sprint status services. Change those calculators, not an isolated dashboard formula. No health write path, notification or automatic action is performed.

## Implementation reference

- REST: [Project health](reference/api/project-health.md).
- [health DTOs and enums](reference/dto/health.md).
- [ProjectHealthService](../src/main/java/team/sprintory_backend/health/services/ProjectHealthService.java).
- [ProjectHealth](../src/main/java/team/sprintory_backend/health/services/ProjectHealth.java).
- [WorkloadService](../src/main/java/team/sprintory_backend/allocation/services/WorkloadService.java).
- Related: [reports-docs](reports-docs.md), [ai-docs](ai-docs.md), [project-lifecycle-docs](project-lifecycle-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
