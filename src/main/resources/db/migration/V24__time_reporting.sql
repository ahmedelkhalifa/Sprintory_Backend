-- PMP-50: project-scoped work-date ranges and stable newest-first pages.
create index idx_time_entry_project_date on time_entry(project_id, work_date desc, id desc)
    where deleted_at is null;
