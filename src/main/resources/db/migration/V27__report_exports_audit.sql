-- PMP-180: extend the existing R05 action constraint without replacing previous actions.
do $$
declare old_expr text;
begin
    select pg_get_expr(conbin, conrelid) into strict old_expr from pg_constraint
        where conrelid = 'audit_log_entries'::regclass and conname = 'ck_audit_log_entries_action';
    alter table audit_log_entries drop constraint ck_audit_log_entries_action;
    execute format('alter table audit_log_entries add constraint ck_audit_log_entries_action check ((%s) or action = ''REPORT_EXPORTED'')', old_expr);
end $$;
