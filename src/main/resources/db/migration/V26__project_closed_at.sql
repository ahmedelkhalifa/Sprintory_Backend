-- PMP-55 (R22): when a project stopped being ACTIVE, so the workload history counts allocations
-- in completed or archived projects only for the days before. Contract: docs/reports-docs.md §8.
-- PMP-63 (complete, archive, restore) maintains it: set on leaving ACTIVE, kept on
-- COMPLETED -> ARCHIVED, cleared on reopen or restore to ACTIVE.

alter table projects add column closed_at timestamp(6) with time zone;

-- Projects already closed: their last update is the best date there is. updated_at is a local
-- timestamp; the cast uses the session time zone, which the JDBC driver sets to the server's.
update projects
set closed_at = coalesce(updated_at, created_at, now())
where lifecycle_status <> 'ACTIVE';
