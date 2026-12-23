package team.sprintory_backend.task.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.sprint.models.SprintTotals;
import team.sprintory_backend.task.models.Task;

import java.util.Collection;
import team.sprintory_backend.project.models.BoardColumnCategory;
import java.util.List;
import java.util.Optional;

/** Deleted tasks are never returned: {@code Task} carries {@code @SQLRestriction}. */
@Repository
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    @Query("select distinct t from Task t join fetch t.status left join fetch t.assignees where t.project.id = :projectId order by t.id")
    List<Task> findRiskTasks(@Param("projectId") Long projectId);


    /**
     * Looks the task up inside the project, so a task id from another project gives 404 instead
     * of leaking across projects. Fetches the status column for the response.
     */
    @EntityGraph(attributePaths = {"status"})
    Optional<Task> findByIdAndProjectId(Long id, Long projectId);

    /** The live tasks and subtasks of the project among these ids; others' and deleted ones are left out. */
    List<Task> findByProjectIdAndIdIn(Long projectId, Collection<Long> ids);

    /** The live tasks with these numbers (the part after "KEY-"): keys found in GitHub text (R28). */
    @EntityGraph(attributePaths = {"status"})
    List<Task> findByProjectIdAndNumberIn(Long projectId, Collection<Integer> numbers);

    /**
     * The personal calendar feed (R28): live tasks and subtasks assigned to the user that have a
     * due date, in ACTIVE projects of unarchived workspaces where the user is still a member.
     */
    @Query("select t from Task t join fetch t.project p join fetch p.workspace w join fetch t.status "
            + "where exists (select 1 from Task assigned join assigned.assignees a where assigned.id = t.id and a.id = :userId) and t.dueDate is not null "
            + "and p.lifecycleStatus = team.sprintory_backend.project.models.ProjectLifecycleState.ACTIVE "
            + "and w.archivedAt is null "
            + "and exists (select m.id from ProjectMember m where m.project = p and m.user.id = :userId)")
    List<Task> findPersonalCalendarTasks(@Param("userId") Long userId);

    /** The project calendar feed (R28): live tasks and subtasks with a due date. */
    @EntityGraph(attributePaths = {"status"})
    List<Task> findByProjectIdAndDueDateIsNotNull(Long projectId);

    /** The filtered task list; the status column, assignee and milestone come in the same query. */
    @Override
    @EntityGraph(attributePaths = {"status", "milestone"})
    Page<Task> findAll(Specification<Task> spec, Pageable pageable);

    @Query("select t from Task t join fetch t.status where t.project.id = :projectId order by t.number, t.id")
    List<Task> findForClosure(@Param("projectId") Long projectId);

    /** Sprint order; the parent owns the assignment, and subtasks follow it. */
    List<Task> findBySprintIdAndParentIsNullOrderBySprintPositionAscIdAsc(Long sprintId);

    /** Unlink ALL tasks, including soft-deleted ones hidden by @SQLRestriction. */
    @Modifying(flushAutomatically = true)
    @Query(value = "update tasks set sprint_id = null, sprint_position = null where sprint_id = :sprintId",
            nativeQuery = true)
    int clearSprintAssignmentsIncludingDeleted(@Param("sprintId") Long sprintId);

    /** PMP-53: open assigned top-level tasks, grouped by the requested people in this project. */
    @Query("""
            select a.id, count(t) from Task t join t.assignees a
            where t.project.id = :projectId and t.parent is null
              and a.id in :userIds and t.status.category <> :done
            group by a.id
            """)
    List<Object[]> countOpenAssignedTopLevel(@Param("projectId") Long projectId,
                                            @Param("userIds") Collection<Long> userIds,
                                            @Param("done") BoardColumnCategory done);

    /** Only live top-level tasks count for board WIP. */
    long countByProjectIdAndStatusIdAndParentIsNull(Long projectId, Long statusId);

    long countByParentId(Long parentId);

    /** Live subtasks in the column whose parent is in the sprint: the Scrum board's subtask count (PMP-40). */
    long countByProjectIdAndStatusIdAndParentSprintId(Long projectId, Long statusId, Long sprintId);

    /** Active child tasks with this status, for column deletion UI (not WIP). */
    long countByProjectIdAndStatusIdAndParentIsNotNull(Long projectId, Long statusId);

    long countByParentIdAndStatusCategoryNot(Long parentId, BoardColumnCategory category);

    /**
     * Open subtasks of the given parents outside one column: a column delete moves that column's
     * subtasks along with their parents, so only the others stay open.
     */
    long countByParentIdInAndStatusCategoryNotAndStatusIdNot(Collection<Long> parentIds,
                                                             BoardColumnCategory category, Long statusId);

    @EntityGraph(attributePaths = {"status"})
    List<Task> findByParentIdOrderByIdAsc(Long parentId);

    /** One query per task page, not a pair of subtask-count queries per task. */
    @Query(value = "select t.parent_task_id, count(*), "
            + "sum(case when c.category = 'DONE' then 1 else 0 end) "
            + "from tasks t join project_board_columns c on c.id = t.status_column_id "
            + "where t.deleted_at is null and t.parent_task_id in (:parentIds) "
            + "group by t.parent_task_id", nativeQuery = true)
    List<Object[]> findSubtaskProgress(@Param("parentIds") Collection<Long> parentIds);

    /**
     * The progress of several milestones in one query (docs/milestones-docs.md §4): per milestone
     * id, the number of tasks, of done tasks, and their story points (unestimated = 0), over live
     * top-level tasks. A milestone without tasks has no row.
     */
    @Query("""
            select t.milestone.id, count(t),
                sum(case when t.status.category = :done then 1 else 0 end),
                coalesce(sum(t.estimate), 0),
                coalesce(sum(case when t.status.category = :done then t.estimate else 0 end), 0)
            from Task t
            where t.milestone.id in :milestoneIds and t.parent is null
            group by t.milestone.id""")
    List<Object[]> countByMilestone(@Param("milestoneIds") Collection<Long> milestoneIds,
                                    @Param("done") BoardColumnCategory done);

    /** A sprint's live top-level tasks now, for its burndown snapshot (docs/burndown-docs.md §3.5). */
    @Query("""
            select new team.sprintory_backend.sprint.models.SprintTotals(
                coalesce(sum(t.estimate), 0),
                coalesce(sum(case when t.status.category <> :done then t.estimate else 0 end), 0),
                count(t),
                coalesce(sum(case when t.status.category <> :done then 1 else 0 end), 0),
                coalesce(sum(case when t.estimate is null then 1 else 0 end), 0))
            from Task t
            where t.sprint.id = :sprintId and t.parent is null""")
    SprintTotals sprintTotals(@Param("sprintId") Long sprintId,
                              @Param("done") BoardColumnCategory done);

    /** The project of a live task, without loading it: linking locks the project before loading the task. */
    @Query("select t.project.id from Task t where t.id = :id")
    Optional<Long> findProjectIdById(@Param("id") Long id);

    /** The live top-level tasks of the project among these ids, with their milestone (bulk link). */
    @EntityGraph(attributePaths = "milestone")
    List<Task> findByIdInAndProjectIdAndParentIsNull(Collection<Long> ids, Long projectId);

    /** The live tasks linked to a milestone. */
    List<Task> findByMilestoneId(Long milestoneId);

    /** Unlinks every task of a milestone, deleted ones included (native: @SQLRestriction hides them). */
    @Modifying(flushAutomatically = true)
    @Query(value = "update tasks set milestone_id = null where milestone_id = :milestoneId", nativeQuery = true)
    int clearMilestoneIncludingDeleted(@Param("milestoneId") Long milestoneId);

    /**
     * Deleted tasks cannot be fetched by JPA because Task has @SQLRestriction. A task whose sprint
     * has ended (closed or cancelled) comes back to the backlog, never into read-only work.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            update tasks t set deleted_at = null, deleted_with_parent_id = null,
                updated_at = now(), updated_by = :actor,
                sprint_id = case when exists (
                    select 1 from sprints s where s.id = t.sprint_id and s.status in ('COMPLETED', 'CANCELLED')
                ) then null else t.sprint_id end,
                sprint_position = case when exists (
                    select 1 from sprints s where s.id = t.sprint_id and s.status in ('COMPLETED', 'CANCELLED')
                ) then null else t.sprint_position end,
                status_column_id = case when exists (
                    select 1 from project_board_columns c
                    where c.id = t.status_column_id and c.deleted_at is null
                ) then t.status_column_id else :fallbackId end
            where t.project_id = :projectId and t.id = :taskId and t.deleted_at is not null
              and (t.parent_task_id is null or exists (
                  select 1 from tasks p where p.id = t.parent_task_id
                  and p.project_id = t.project_id and p.deleted_at is null
              ))
            """, nativeQuery = true)
    int restoreOne(@Param("projectId") Long projectId, @Param("taskId") Long taskId,
                   @Param("fallbackId") Long fallbackId, @Param("actor") String actor);

    /** Only children deleted as a direct consequence of this parent's deletion. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            update tasks t set deleted_at = null, deleted_with_parent_id = null,
                updated_at = now(), updated_by = :actor,
                sprint_id = case when exists (
                    select 1 from sprints s where s.id = t.sprint_id and s.status in ('COMPLETED', 'CANCELLED')
                ) then null else t.sprint_id end,
                sprint_position = case when exists (
                    select 1 from sprints s where s.id = t.sprint_id and s.status in ('COMPLETED', 'CANCELLED')
                ) then null else t.sprint_position end,
                status_column_id = case when exists (
                    select 1 from project_board_columns c
                    where c.id = t.status_column_id and c.deleted_at is null
                ) then t.status_column_id else :fallbackId end
            where t.project_id = :projectId and t.parent_task_id = :parentId
              and t.deleted_with_parent_id = :parentId and t.deleted_at is not null
            """, nativeQuery = true)
    int restoreCascadedChildren(@Param("projectId") Long projectId,
                                 @Param("parentId") Long parentId,
                                 @Param("fallbackId") Long fallbackId, @Param("actor") String actor);

    // --- assignees who leave ---

    /**
     * Unassigns the user from the project's tasks, when they are removed from the project: only
     * project members may be assignees. A bulk update, so it does not touch the audit columns.
     */
    @Modifying
    @Query(value = "delete from task_assignees where project_id = :projectId and user_id = :userId", nativeQuery = true)
    int unassignInProject(@Param("projectId") Long projectId, @Param("userId") Long userId);

    /** The same for every project of a workspace, when the user leaves or is removed from it. */
    @Modifying
    @Query(value = "delete from task_assignees where user_id = :userId "
            + "and project_id in (select id from projects where workspace_id = :workspaceId)", nativeQuery = true)
    int unassignInWorkspace(@Param("workspaceId") Long workspaceId, @Param("userId") Long userId);

    // --- order on the board and in the backlog (see TaskRanks) ---

    /** The highest position in a column, or null if the column is empty. */
    @Query("select max(t.boardPosition) from Task t where t.project.id = :projectId and t.status.id = :statusId and t.parent is null")
    Long findMaxBoardPosition(@Param("projectId") Long projectId, @Param("statusId") Long statusId);

    /** The highest backlog rank in the project, or null if it has no tasks. */
    @Query("select max(t.backlogRank) from Task t where t.project.id = :projectId and t.parent is null")
    Long findMaxBacklogRank(@Param("projectId") Long projectId);

    /** The first rank of the Scrum backlog (top-level, in no sprint); null when it is empty. */
    @Query("select min(t.backlogRank) from Task t where t.project.id = :projectId and t.parent is null "
            + "and t.sprint is null")
    Long findMinBacklogRankOfBacklog(@Param("projectId") Long projectId);

    /**
     * The task right after {@code position} in a column, ignoring {@code taskId} (the one being
     * moved). Pass {@code PageRequest.of(0, 1)}; an empty list means "nothing after it".
     */
    @Query("select t from Task t where t.project.id = :projectId and t.status.id = :statusId "
            + "and t.parent is null and t.id <> :taskId and t.boardPosition > :position order by t.boardPosition, t.id")
    List<Task> findNextInColumn(@Param("projectId") Long projectId, @Param("statusId") Long statusId,
                                @Param("taskId") Long taskId, @Param("position") long position,
                                Pageable limit);

    /** The same for the backlog. */
    @Query("select t from Task t where t.project.id = :projectId "
            + "and t.parent is null and t.id <> :taskId and t.backlogRank > :rank order by t.backlogRank, t.id")
    List<Task> findNextInBacklog(@Param("projectId") Long projectId, @Param("taskId") Long taskId,
                                 @Param("rank") long rank, Pageable limit);

    /** A whole column in board order; used only to renumber it when a move finds no room. */
    @Query("select t from Task t where t.project.id = :projectId and t.status.id = :statusId "
            + "and t.parent is null order by t.boardPosition, t.id")
    List<Task> findColumnInBoardOrder(@Param("projectId") Long projectId, @Param("statusId") Long statusId);

    /** Rehome both parent tasks and subtasks before soft-deleting a board column. */
    @Query("select t from Task t where t.project.id = :projectId and t.status.id = :statusId "
            + "order by t.boardPosition, t.id")
    List<Task> findAllInColumnForDeletion(@Param("projectId") Long projectId,
                                           @Param("statusId") Long statusId);

    /** The whole backlog in order; used only to renumber it when a move finds no room. */
    @Query("select t from Task t where t.project.id = :projectId and t.parent is null order by t.backlogRank, t.id")
    List<Task> findProjectInBacklogOrder(@Param("projectId") Long projectId);

    interface DeletedTaskRow {
        Long getId();
        String getTaskKey();
        String getTitle();
    }

    /**
     * The assistant's restore lookup (docs/ai-docs.md §16.4): deleted tasks of a project whose key or title
     * contains the text, at most 51 so the caller can tell 50 from more. Native because JPA cannot see them.
     */
    @Query(value = """
            select id as "id", task_key as "taskKey", title as "title" from tasks
            where project_id = :projectId and deleted_at is not null
              and strpos(lower(task_key || ' ' || title), lower(:text)) > 0
            order by id limit 51""", nativeQuery = true)
    List<DeletedTaskRow> findDeletedByText(@Param("projectId") Long projectId, @Param("text") String text);

    /** "MOB-42 Title" of a deleted task of this project, for the restore card. */
    @Query(value = "select task_key || ' ' || title from tasks where project_id = :projectId and id = :id "
            + "and deleted_at is not null", nativeQuery = true)
    Optional<String> findDeletedLabel(@Param("projectId") Long projectId, @Param("id") Long id);
}