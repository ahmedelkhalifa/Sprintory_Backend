package team.sprintory_backend.ai.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import team.sprintory_backend.ai.models.PriorityOrder;

import java.util.Optional;

public interface PriorityOrderRepository extends JpaRepository<PriorityOrder, Long> {

    /** A null {@code userId} finds the whole project's order. */
    Optional<PriorityOrder> findByProjectIdAndUserId(Long projectId, Long userId);
}
