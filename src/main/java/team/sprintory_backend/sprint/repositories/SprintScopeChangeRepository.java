package team.sprintory_backend.sprint.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import team.sprintory_backend.sprint.models.SprintScopeChange;

import java.util.List;

public interface SprintScopeChangeRepository extends JpaRepository<SprintScopeChange, Long> {
    Page<SprintScopeChange> findBySprintIdOrderByChangedAtDescIdDesc(Long sprintId, Pageable pageable);
    /** Every post-start change, oldest first, so the last one per task wins (Sprint report, PMP-55). */
    List<SprintScopeChange> findBySprintIdOrderByChangedAtAscIdAsc(Long sprintId);
}
