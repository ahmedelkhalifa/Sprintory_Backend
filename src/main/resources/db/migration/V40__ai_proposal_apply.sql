-- PMP-200: applying the assistant's proposals (docs/ai-docs.md §14).

-- 1. What an applied proposal created or changed (§14.2), so the card still links to it after a reload.
alter table ai_proposals
    add column results text not null default '[]';  -- JSON array, '[]' unless APPLIED

-- 2. "Via assistant" (§14.7): null for every normal change, so existing rows stay as they are.
alter table task_history
    add column source varchar(20),
    add constraint ck_task_history_source check (source in ('ASSISTANT'));

alter table audit_log_entries
    add column source varchar(20),
    add constraint ck_audit_log_entries_source check (source in ('ASSISTANT'));
