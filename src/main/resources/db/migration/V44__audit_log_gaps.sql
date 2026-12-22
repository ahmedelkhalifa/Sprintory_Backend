-- Audit actions for the gaps found on 1 Dec 2026 (docs/audit-log-docs.md §4), keeping every existing
-- value (V35 pattern): workspace archive and restore, sprint start and delete, board column delete,
-- and the Jira import.
do $$
declare old_expr text;
begin
    select pg_get_expr(conbin, conrelid) into strict old_expr from pg_constraint
      where conrelid = 'audit_log_entries'::regclass and conname = 'ck_audit_log_entries_action';
    alter table audit_log_entries drop constraint ck_audit_log_entries_action;
    execute format('alter table audit_log_entries add constraint ck_audit_log_entries_action check ((%s) or action in (''WORKSPACE_ARCHIVED'',''WORKSPACE_RESTORED'',''SPRINT_STARTED'',''SPRINT_DELETED'',''BOARD_COLUMN_DELETED'',''JIRA_IMPORTED''))', old_expr);
end $$;
