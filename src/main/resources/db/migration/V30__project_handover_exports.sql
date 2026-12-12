-- A durable job, not a public download token. Access is checked on every request.
create table project_handover_jobs (
    id uuid primary key,
    project_id bigint not null references projects(id) on delete cascade,
    closure_id bigint not null references project_closure_summaries(id) on delete cascade,
    requested_by bigint references users(id) on delete set null,
    status varchar(12) not null check (status in ('QUEUED','RUNNING','READY','FAILED')),
    requested_at timestamp(6) with time zone not null,
    started_at timestamp(6) with time zone,
    ready_at timestamp(6) with time zone,
    expires_at timestamp(6) with time zone,
    storage_key varchar(36),
    size_bytes bigint,
    error varchar(512),
    constraint ck_handover_ready check (status <> 'READY' or
        (storage_key is not null and size_bytes > 0 and ready_at is not null and expires_at is not null))
);
create unique index uq_handover_project_pending on project_handover_jobs(project_id)
    where status in ('QUEUED','RUNNING');
create index idx_handover_queue on project_handover_jobs(requested_at,id) where status='QUEUED';
create index idx_handover_project on project_handover_jobs(project_id,requested_at desc);

do $$
declare old_expr text;
begin
    select pg_get_expr(conbin, conrelid) into strict old_expr from pg_constraint
        where conrelid = 'notifications'::regclass and conname = 'ck_notifications_type';
    alter table notifications drop constraint ck_notifications_type;
    execute format('alter table notifications add constraint ck_notifications_type check ((%s) or type in (''PROJECT_HANDOVER_READY'',''PROJECT_HANDOVER_FAILED''))', old_expr);
end $$;
