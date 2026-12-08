package team.sprintory_backend.allocation.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.allocation.models.Allocation;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectRole;

import java.util.Collection;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Every JPA query here sees live allocations only ({@code @SQLRestriction} on {@link Allocation}).
 * That does not hide allocations of soft-deleted tasks, so the queries below add
 * {@link #LIVE_TASK} themselves: such allocations are ignored until the task is restored.
 */
@Repository
public interface AllocationRepository extends JpaRepository<Allocation, Long> {

    /** A project allocation, or a task allocation whose task is not deleted. */
    String LIVE_TASK = "(a.taskId is null or exists "
            + "(select t.id from Task t where t.id = a.taskId and t.deletedAt is null))";

    /** The person's allocations in the project, both kinds: overlap check, warnings, "My allocations". */
    @Query("select a from Allocation a left join fetch a.task "
            + "where a.project.id = :projectId and a.user.id = :userId and " + LIVE_TASK)
    List<Allocation> findLiveByProjectIdAndUserId(@Param("projectId") Long projectId, @Param("userId") Long userId);

    /** Everyone's allocations in the project, both kinds, for the Allocations page. */
    @Query("select a from Allocation a join fetch a.user left join fetch a.task "
            + "where a.project.id = :projectId and " + LIVE_TASK)
    List<Allocation> findLiveByProjectId(@Param("projectId") Long projectId);

    /**
     * The person's project allocations in the workspace's other projects with this lifecycle state
     * (callers pass {@code ACTIVE}), except those that ended before {@code from}: the "other
     * projects" share of the cross-project total. Task allocations never count there.
     */
    @Query("select a from Allocation a where a.user.id = :userId and a.workspace.id = :workspaceId "
            + "and a.project.id <> :projectId and a.task is null and a.project.lifecycleStatus = :state "
            + "and (a.endDate is null or a.endDate >= :from)")
    List<Allocation> findInOtherProjects(@Param("userId") Long userId, @Param("workspaceId") Long workspaceId,
                                         @Param("projectId") Long projectId, @Param("state") ProjectLifecycleState state,
                                         @Param("from") LocalDate from);

    /** Workload: scalar rows for all requested people in one query. Current membership matters
     * even for historical periods. The raw taskId excludes soft-deleted task allocations too. */
    @Query("""
            select a.user.id, a.project.id, a.startDate, a.endDate, a.percent
            from Allocation a
            where a.workspace.id = :workspaceId and a.user.id in :userIds
              and a.taskId is null and a.project.lifecycleStatus = :state
              and a.startDate <= :to and (a.endDate is null or a.endDate >= :from)
              and exists (select pm.id from ProjectMember pm join pm.roles r
                          where pm.project.id = a.project.id and pm.user.id = a.user.id and r <> :viewer)
              and exists (select wm.id from WorkspaceMember wm
                          where wm.workspace.id = :workspaceId and wm.user.id = a.user.id)
            """)
    List<Object[]> findWorkloadSpans(@Param("workspaceId") Long workspaceId,
                                    @Param("userIds") Collection<Long> userIds,
                                    @Param("state") ProjectLifecycleState state,
                                    @Param("viewer") ProjectRole viewer,
                                    @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * Workload history (PMP-55, docs/reports-docs.md §6): {@link #findWorkloadSpans} for past weeks.
     * No lifecycle or membership filter, so closed projects and people who have left still count;
     * the project's state and {@code closedAt} come along so the caller stops counting a project
     * from the day it closed. Rows: user id, project id, start, end, percent, state, closedAt.
     */
    @Query("""
            select a.user.id, a.project.id, a.startDate, a.endDate, a.percent,
                   a.project.lifecycleStatus, a.project.closedAt
            from Allocation a
            where a.workspace.id = :workspaceId and a.user.id in :userIds
              and a.taskId is null
              and a.startDate <= :to and (a.endDate is null or a.endDate >= :from)
            """)
    List<Object[]> findHistorySpans(@Param("workspaceId") Long workspaceId,
                                    @Param("userIds") Collection<Long> userIds,
                                    @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * Everyone who had a project allocation in this project during the range; the caller removes
     * the current members to find the former ones (workload history, AC 29).
     */
    @Query("""
            select distinct a.user.id from Allocation a
            where a.project.id = :projectId and a.taskId is null
              and a.startDate <= :to and (a.endDate is null or a.endDate >= :from)
            """)
    List<Long> findAllocatedUserIds(@Param("projectId") Long projectId,
                                    @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** A task's allocations; the caller has checked that the task is live. */
    @Query("select a from Allocation a join fetch a.user where a.task.id = :taskId order by a.startDate, a.id")
    List<Allocation> findByTaskId(@Param("taskId") Long taskId);

    // --- someone leaves the project or workspace, or becomes Viewer only (docs/allocations-docs.md §5) ---
    // Bulk updates, so they also reach allocations of deleted tasks: a restored task never brings
    // back an allocation of someone who left. Past allocations stay as they were.

    /** Allocations running today end today. */
    @Modifying
    @Query("update Allocation a set a.endDate = :today where a.project.id = :projectId and a.user.id = :userId "
            + "and a.deletedAt is null and a.startDate <= :today and (a.endDate is null or a.endDate > :today)")
    int endRunningInProject(@Param("projectId") Long projectId, @Param("userId") Long userId,
                            @Param("today") LocalDate today);

    /** Allocations that have not started yet are soft-deleted. */
    @Modifying
    @Query("update Allocation a set a.deletedAt = :now where a.project.id = :projectId and a.user.id = :userId "
            + "and a.deletedAt is null and a.startDate > :today")
    int deleteFutureInProject(@Param("projectId") Long projectId, @Param("userId") Long userId,
                              @Param("today") LocalDate today, @Param("now") Instant now);

    /** {@link #endRunningInProject} for every project of the workspace. */
    @Modifying
    @Query("update Allocation a set a.endDate = :today where a.workspace.id = :workspaceId and a.user.id = :userId "
            + "and a.deletedAt is null and a.startDate <= :today and (a.endDate is null or a.endDate > :today)")
    int endRunningInWorkspace(@Param("workspaceId") Long workspaceId, @Param("userId") Long userId,
                              @Param("today") LocalDate today);

    /** {@link #deleteFutureInProject} for every project of the workspace. */
    @Modifying
    @Query("update Allocation a set a.deletedAt = :now where a.workspace.id = :workspaceId and a.user.id = :userId "
            + "and a.deletedAt is null and a.startDate > :today")
    int deleteFutureInWorkspace(@Param("workspaceId") Long workspaceId, @Param("userId") Long userId,
                                @Param("today") LocalDate today, @Param("now") Instant now);

    /** The person no longer counts in this project from tomorrow on. No audit entry, no notification. */
    default void endOrDeleteInProject(Long projectId, Long userId) {
        LocalDate today = LocalDate.now();
        endRunningInProject(projectId, userId, today);
        deleteFutureInProject(projectId, userId, today, Instant.now());
    }

    /** The same for every project of the workspace. */
    default void endOrDeleteInWorkspace(Long workspaceId, Long userId) {
        LocalDate today = LocalDate.now();
        endRunningInWorkspace(workspaceId, userId, today);
        deleteFutureInWorkspace(workspaceId, userId, today, Instant.now());
    }

    /**
     * The project of a live allocation, without loading it: a write locks the project first and
     * only then loads the allocation. Empty for an allocation of a deleted task.
     */
    @Query("select a.project.id from Allocation a where a.id = :id and " + LIVE_TASK)
    Optional<Long> findProjectIdById(@Param("id") Long id);
}
