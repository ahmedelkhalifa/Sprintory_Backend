-- SPR-184: canonical many-to-many assignments, no primary assignee.
-- Keep project_id in the relation for composite FKs; Hibernate supplies task_id and user_id.
create table task_assignees (
    task_id bigint not null,
    user_id bigint not null,
    project_id bigint not null,
    primary key (task_id, user_id),
    constraint fk_task_assignees_task foreign key (project_id, task_id)
        references tasks(project_id, id) on delete cascade,
    constraint fk_task_assignees_member foreign key (project_id, user_id)
        references project_members(project_id, user_id) on delete cascade
);
create index idx_task_assignees_user on task_assignees(user_id, task_id);
create index idx_task_assignees_member on task_assignees(project_id, user_id);
create function sprintory_task_assignee_project() returns trigger language plpgsql as $$
begin
    select project_id into new.project_id from tasks where id = new.task_id;
    return new;
end $$;
create trigger task_assignee_project before insert or update of task_id on task_assignees
    for each row execute function sprintory_task_assignee_project();
insert into task_assignees(task_id, user_id)
    select t.id, t.assignee_id from tasks t join project_members m
    on m.project_id=t.project_id and m.user_id=t.assignee_id;
alter table tasks drop column assignee_id;
-- SPR-179 (if present): the relation can change without a task row change, including FK cascades.
do $$ begin
    if to_regprocedure('sprintory_work_changed()') is not null then
        execute 'create trigger work_changed_task_assignees after insert or update or delete on task_assignees for each row execute function sprintory_work_changed(''project'')';
    end if;
end $$;
