# Project lifecycle, closure and handover

## Lifecycle
ARCHIVE_PROJECT (PM or workspace admin) controls transitions in an active workspace:
- ACTIVE → COMPLETED via complete, with openTasks = LEAVE_OPEN or CLOSE_AS_WONT_DO and optional lessons learned.
- ACTIVE/COMPLETED → ARCHIVED via archive (optional reason).
- ARCHIVED → recorded predecessor via restore.
- COMPLETED → ACTIVE via reopen.

A Scrum project with an ACTIVE sprint cannot complete/archive. There is no project-key reuse. Normal writes require ACTIVE plus active workspace; completed/archived are readable within existing permissions. ClosedAsWontDo is resolution, not DONE: the column remains unchanged, the task is not counted as delivered, and reopening clears the resolution without discarding history. closed_at tracks when a project leaves active; archive from completed preserves it. Keep the project lifecycle lock for every transactional writer.

## Closure data and handover
Completion appends an immutable closure snapshot; reads use VIEW_WORK. Reopening retains earlier snapshots, and completion produces a new one. Legacy completed projects without snapshots do not receive fabricated summaries.

Handover requires a completed project with a saved summary and actual membership plus VIEW_WORK and ARCHIVE_PROJECT. Request returns a queued job; poll list/status until READY, then download authenticated ZIP. Statuses QUEUED, RUNNING, READY, FAILED, EXPIRED. One pending project job; existing valid own packages can be reused. Packages expire after seven days from readiness; reopening invalidates earlier jobs/packages. Archive blocks completed-project download until restored.

The ZIP holds frozen closure HTML/JSON, task CSV/JSON, comments/history, attachment metadata and authorized stored attachment bytes. This is a handover package, not a complete database backup; no chat, secrets or storage credentials. Worker persists/claims jobs and uses the existing local/S3 storage, enforcing row/byte/deadline limits. Failed/expired state is visible, not a silently incomplete archive. Lifecycle events, audit and notifications use the normal transaction and delivery boundaries.

## Implementation reference

- REST: [Project lifecycle](reference/api/project-lifecycle.md).
- [project DTOs and enums](reference/dto/project.md).
- [ProjectLifecycleService](../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java).
- [HandoverService](../src/main/java/team/sprintory_backend/project/handover/HandoverService.java).
- [HandoverWorker](../src/main/java/team/sprintory_backend/project/handover/HandoverWorker.java).
- [HandoverArchiveBuilder](../src/main/java/team/sprintory_backend/project/handover/HandoverArchiveBuilder.java).
- Related: [projects-docs](projects-docs.md), [s3-storage-docs](s3-storage-docs.md), [notifications-docs](notifications-docs.md), [reports-docs](reports-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
