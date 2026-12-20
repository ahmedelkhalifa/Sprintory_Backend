-- PMP-199: private saved chat and project-wide progress summaries.
create table ai_conversations (
    id uuid primary key,
    project_id bigint not null,
    user_id bigint not null,
    title varchar(120) not null,
    renamed boolean not null default false,
    created_at timestamptz not null,
    last_message_at timestamptz,
    next_sequence bigint not null default 1,
    reservation uuid,
    reserved_until timestamptz,
    foreign key (project_id,user_id) references project_members(project_id,user_id) on delete cascade
);
create index idx_ai_conversations_owner on ai_conversations(project_id,user_id, (coalesce(last_message_at,created_at)) desc,id);
create index idx_ai_conversations_expiry on ai_conversations ((coalesce(last_message_at,created_at)));

create table ai_messages (
    id uuid primary key,
    conversation_id uuid not null references ai_conversations(id) on delete cascade,
    sequence bigint not null,
    role varchar(12) not null check (role in ('USER','ASSISTANT')),
    text text not null,
    sources text not null,
    steps text not null,
    proposal_ids text not null,
    visibility text not null,
    stop_reason varchar(20),
    created_at timestamptz not null,
    prompt_tokens integer,
    completion_tokens integer,
    unique(conversation_id,sequence)
);

create table ai_saved_summaries (
    id uuid primary key,
    project_id bigint not null references projects(id) on delete cascade,
    kind varchar(12) not null check (kind in ('PROJECT','SPRINT','WEEKLY')),
    sprint_id bigint references sprints(id) on delete cascade,
    text text not null,
    mode varchar(8) not null check (mode in ('AI','BASIC')),
    key_numbers text not null,
    sources text not null,
    generated_by bigint not null,
    generated_by_name text not null,
    generated_at timestamptz not null,
    report_date date not null,
    period_from date,
    period_to date,
    risk_comparison_at timestamptz,
    risk_keys text not null,
    check ((kind = 'SPRINT') = (sprint_id is not null))
);
create unique index uq_ai_summary_project on ai_saved_summaries(project_id,kind) where sprint_id is null;
create unique index uq_ai_summary_sprint on ai_saved_summaries(project_id,kind,sprint_id) where sprint_id is not null;

create table ai_summary_generation (
    project_id bigint not null,
    user_id bigint not null,
    kind varchar(12) not null check (kind in ('PROJECT','SPRINT','WEEKLY')),
    last_success_at timestamptz,
    reservation uuid,
    reserved_until timestamptz,
    primary key(project_id,user_id,kind),
    foreign key(project_id,user_id) references project_members(project_id,user_id) on delete cascade
);
