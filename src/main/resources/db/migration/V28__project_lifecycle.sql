-- PMP-186: extend the existing project lifecycle foundation.
alter table projects add column archived_from varchar(20);
alter table projects add column archive_reason varchar(1000);
alter table projects add column archived_at timestamp(6) with time zone;
-- Historical archived rows have no recorded predecessor. Restore them to ACTIVE.
update projects set archived_from = 'ACTIVE', archived_at = coalesce(closed_at, now())
where lifecycle_status = 'ARCHIVED';
alter table projects add constraint ck_projects_archived_from
    check (archived_from is null or archived_from in ('ACTIVE', 'COMPLETED'));
