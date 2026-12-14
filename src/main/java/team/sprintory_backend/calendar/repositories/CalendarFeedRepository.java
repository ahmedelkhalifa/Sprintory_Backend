package team.sprintory_backend.calendar.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.calendar.models.CalendarFeed;

import java.util.List;
import java.util.Optional;

public interface CalendarFeedRepository extends JpaRepository<CalendarFeed, Long> {

    /** A feed download: the token's hash, with its owner and project. */
    @Query("select f from CalendarFeed f join fetch f.user left join fetch f.project p left join fetch p.workspace "
            + "where f.tokenHash = :tokenHash")
    Optional<CalendarFeed> findByTokenHash(@Param("tokenHash") String tokenHash);

    Optional<CalendarFeed> findByUserIdAndProjectIsNull(Long userId);

    Optional<CalendarFeed> findByUserIdAndProjectId(Long userId, Long projectId);

    /** The caller's feeds, personal and per project (the Calendar feeds page). */
    @Query("select f from CalendarFeed f left join fetch f.project where f.user.id = :userId")
    List<CalendarFeed> findAllByUser(@Param("userId") Long userId);

    /** When someone leaves a project, or is removed from it: their feed of it stops for good. */
    @Modifying
    @Query("delete from CalendarFeed f where f.project.id = :projectId and f.user.id = :userId")
    int deleteInProject(@Param("projectId") Long projectId, @Param("userId") Long userId);

    /** The same for every project of a workspace, when someone leaves it or is removed from it. */
    @Modifying
    @Query("delete from CalendarFeed f where f.user.id = :userId and f.project.id in "
            + "(select p.id from Project p where p.workspace.id = :workspaceId)")
    int deleteInWorkspace(@Param("workspaceId") Long workspaceId, @Param("userId") Long userId);
}
