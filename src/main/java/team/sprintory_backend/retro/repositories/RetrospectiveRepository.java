package team.sprintory_backend.retro.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.retro.models.Retrospective;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RetrospectiveRepository extends JpaRepository<Retrospective, Long> {

    Optional<Retrospective> findBySprintId(Long sprintId);

    /** The retro id of one sprint, for {@code SprintResponse.retroId}. */
    @Query("select r.id from Retrospective r where r.sprint.id = :sprintId")
    Optional<Long> findIdBySprintId(@Param("sprintId") Long sprintId);

    /** The project's id, so the project row is locked before the retro row. */
    @Query("select r.project.id from Retrospective r where r.id = :retroId")
    Optional<Long> findProjectIdById(@Param("retroId") Long retroId);

    /** The retros of several sprints in one query, for the sprint history. */
    List<Retrospective> findBySprintIdIn(Collection<Long> sprintIds);

    /**
     * The project's latest retro before the sprint with this number, for {@code previousActions}.
     * A sprint in between without a retro is skipped.
     */
    Optional<Retrospective> findFirstByProjectIdAndSprintNumberLessThanOrderBySprintNumberDesc(Long projectId,
                                                                                              int sprintNumber);

    /**
     * Loads the retro with a row lock. Every change inside a retro takes it (cards, votes, actions,
     * close): two votes by one person cannot both pass the 3-per-retro check, and no change lands
     * after the close.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Retrospective r where r.id = :retroId")
    Optional<Retrospective> lockById(@Param("retroId") Long retroId);
}
