package team.sprintory_backend.project.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectLifecycleState;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    /** Fetches the workspace too, so the access check can read it without another query. */
    @Query("select p from Project p join fetch p.workspace where p.id = :projectId")
    Optional<Project> findWithWorkspaceById(@Param("projectId") Long projectId);

    /** Keys are stored upper-case, so the caller passes the normalized key. */
    boolean existsByWorkspaceIdAndKey(Long workspaceId, String key);

    /**
     * Reserves the next task number (story 9). The UPDATE locks the project row until the
     * transaction ends, so two tasks created at the same moment get different numbers. Read the
     * new value with {@link #findLastTaskNumber} in the same transaction.
     */
    @Modifying(flushAutomatically = true)
    @Query("update Project p set p.lastTaskNumber = p.lastTaskNumber + 1 where p.id = :projectId")
    int incrementTaskNumber(@Param("projectId") Long projectId);

    /** Sets or clears the logo (docs/images-docs.md); the old file goes with the nightly clean-up. */
    @Modifying(flushAutomatically = true)
    @Query("update Project p set p.logoKey = :key where p.id = :projectId")
    int setLogoKey(@Param("projectId") Long projectId, @Param("key") String key);

    /** A scalar query, so it reads the database and not a project already loaded in memory. */
    @Query("select p.lastTaskNumber from Project p where p.id = :projectId")
    int findLastTaskNumber(@Param("projectId") Long projectId);

    /** Read current state from the database, not an already managed entity. */
    @Query("select p.lifecycleStatus from Project p where p.id = :projectId")
    Optional<ProjectLifecycleState> findLifecycleState(@Param("projectId") Long projectId);

    /** Scalar row lock: even an already managed Project cannot conceal a concurrent transition. */
    @Query(value = "select lifecycle_status from projects where id = :projectId for update", nativeQuery = true)
    Optional<String> lockLifecycleState(@Param("projectId") Long projectId);

    /**
     * Locks the project row until the transaction ends, so role changes in one project run one at
     * a time and two of them cannot both pass the "at least one Project Manager" check.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :projectId")
    Optional<Project> lockById(@Param("projectId") Long projectId);

    /**
     * Locks the workspace's projects in which the user holds the role, in id order. Used before
     * removing someone from the workspace, so that a Project Manager stepping down at the same
     * moment cannot leave a project without one.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id in (select pm.project.id from ProjectMember pm join pm.roles r "
            + "where pm.project.workspace.id = :workspaceId and pm.user.id = :userId and r = :role) "
            + "order by p.id")
    List<Project> lockAllWhereMemberHasRole(@Param("workspaceId") Long workspaceId,
                                            @Param("userId") Long userId,
                                            @Param("role") ProjectRole role);

    /**
     * One page of a workspace's projects whose name contains the search, for admins.
     * {@code pattern} is "%" for no search (see Pageables.containsPattern).
     */
    @Query("select p from Project p where p.workspace.id = :workspaceId and lower(p.name) like :pattern and p.lifecycleStatus <> team.sprintory_backend.project.models.ProjectLifecycleState.ARCHIVED "
            + "order by p.name, p.id")
    Page<Project> searchByWorkspaceId(@Param("workspaceId") Long workspaceId,
                                      @Param("pattern") String pattern,
                                      Pageable pageable);

    @Query("select p from Project p where p.workspace.id = :workspaceId and lower(p.name) like :pattern order by p.name, p.id")
    Page<Project> searchIncludingArchived(@Param("workspaceId") Long workspaceId,
                                         @Param("pattern") String pattern, Pageable pageable);

    @Query(value = "select pm.project from ProjectMember pm where pm.project.workspace.id = :workspaceId "
            + "and pm.user.id = :userId and lower(pm.project.name) like :pattern order by pm.project.name, pm.project.id",
            countQuery = "select count(pm) from ProjectMember pm where pm.project.workspace.id = :workspaceId "
                    + "and pm.user.id = :userId and lower(pm.project.name) like :pattern")
    Page<Project> searchIncludingArchivedForMember(@Param("workspaceId") Long workspaceId,
                                                   @Param("userId") Long userId,
                                                   @Param("pattern") String pattern, Pageable pageable);

    @Query("select p from Project p where p.workspace.id = :workspaceId and lower(p.name) like :pattern and p.lifecycleStatus = :state order by p.name, p.id")
    Page<Project> searchByState(@Param("workspaceId") Long workspaceId, @Param("pattern") String pattern,
                                @Param("state") ProjectLifecycleState state, Pageable pageable);

    @Query(value = "select pm.project from ProjectMember pm where pm.project.workspace.id = :workspaceId "
            + "and pm.user.id = :userId and lower(pm.project.name) like :pattern and pm.project.lifecycleStatus = :state order by pm.project.name, pm.project.id",
            countQuery = "select count(pm) from ProjectMember pm where pm.project.workspace.id = :workspaceId "
                    + "and pm.user.id = :userId and lower(pm.project.name) like :pattern and pm.project.lifecycleStatus = :state")
    Page<Project> searchByStateForMember(@Param("workspaceId") Long workspaceId, @Param("userId") Long userId,
                                         @Param("pattern") String pattern, @Param("state") ProjectLifecycleState state,
                                         Pageable pageable);

    /** The same, limited to the projects the user is a member of, for plain members. */
    @Query(value = "select pm.project from ProjectMember pm where pm.project.workspace.id = :workspaceId "
            + "and pm.user.id = :userId and lower(pm.project.name) like :pattern and pm.project.lifecycleStatus <> team.sprintory_backend.project.models.ProjectLifecycleState.ARCHIVED "
            + "order by pm.project.name, pm.project.id",
            countQuery = "select count(pm) from ProjectMember pm where pm.project.workspace.id = :workspaceId "
                    + "and pm.user.id = :userId and lower(pm.project.name) like :pattern and pm.project.lifecycleStatus <> team.sprintory_backend.project.models.ProjectLifecycleState.ARCHIVED")
    Page<Project> searchByWorkspaceIdAndMemberId(@Param("workspaceId") Long workspaceId,
                                                 @Param("userId") Long userId,
                                                 @Param("pattern") String pattern,
                                                 Pageable pageable);
}