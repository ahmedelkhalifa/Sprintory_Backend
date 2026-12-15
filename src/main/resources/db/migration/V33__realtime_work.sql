-- SPR-179: transactional, project-scoped invalidation; PostgreSQL sends NOTIFY only on commit.
-- No task content is included. Repeated project IDs within a transaction are folded by PostgreSQL.
create function sprintory_work_changed() returns trigger language plpgsql as $$
declare row_data jsonb; project bigint;
begin
    if TG_OP = 'DELETE' then row_data := to_jsonb(OLD); else row_data := to_jsonb(NEW); end if;
    if TG_ARGV[0] = 'project' then
        project := (row_data->>'project_id')::bigint;
    elsif TG_ARGV[0] = 'self' then
        project := (row_data->>'id')::bigint;
    elsif TG_ARGV[0] = 'task' then
        select project_id into project from tasks where id = (row_data->>'task_id')::bigint;
    end if;
    if project is not null then perform pg_notify('sprintory_work_changed', project::text); end if;
    return null;
end $$;

create trigger work_changed_tasks after insert or update or delete on tasks
    for each row execute function sprintory_work_changed('project');
create trigger work_changed_project_board_columns after insert or update or delete on project_board_columns
    for each row execute function sprintory_work_changed('project');
create trigger work_changed_sprints after insert or update or delete on sprints
    for each row execute function sprintory_work_changed('project');
create trigger work_changed_project_members after insert or update or delete on project_members
    for each row execute function sprintory_work_changed('project');
create trigger work_changed_projects after insert or update or delete on projects
    for each row execute function sprintory_work_changed('self');
create trigger work_changed_milestones after insert or update or delete on milestones
    for each row execute function sprintory_work_changed('project');
create trigger work_changed_task_dependency after insert or update or delete on task_dependency
    for each row execute function sprintory_work_changed('project');
create trigger work_changed_task_labels after insert or update or delete on task_labels
    for each row execute function sprintory_work_changed('task');
create trigger work_changed_github_links after insert or update or delete on github_links
    for each row execute function sprintory_work_changed('task');
