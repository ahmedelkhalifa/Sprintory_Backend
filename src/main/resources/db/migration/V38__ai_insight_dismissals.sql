-- The project membership is the parent of a personal dismissal. All existing
-- membership removal paths therefore delete dismissals in the same transaction.
-- The FK also prevents concurrent dismissal insertion from surviving removal.
create table ai_insight_dismissals (
    user_id bigint not null,
    project_id bigint not null,
    insight_key varchar(128) not null,
    dismissed_at timestamptz not null,
    primary key (user_id, project_id, insight_key),
    constraint fk_ai_dismissal_member foreign key (project_id, user_id)
        references project_members(project_id, user_id) on delete cascade
);
create index idx_ai_dismissal_member on ai_insight_dismissals(project_id, user_id);
