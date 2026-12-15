-- A merged pull request could not move a task to Done because it is blocked or has open
-- subtasks (R28, docs/integrations-docs.md §4.5): its watchers are told why.
do $$
declare old_expr text;
begin
    select pg_get_expr(conbin, conrelid) into strict old_expr from pg_constraint
        where conrelid = 'notifications'::regclass and conname = 'ck_notifications_type';
    alter table notifications drop constraint ck_notifications_type;
    execute format('alter table notifications add constraint ck_notifications_type check ((%s) or type = ''GITHUB_MOVE_SKIPPED'')', old_expr);
end $$;
