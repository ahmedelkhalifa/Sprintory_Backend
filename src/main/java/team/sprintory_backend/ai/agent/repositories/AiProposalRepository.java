package team.sprintory_backend.ai.agent.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.ai.agent.models.AiProposal;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AiProposalRepository extends JpaRepository<AiProposal, UUID> {

    /** A proposal belongs to one user in one project; for anyone else it does not exist. */
    Optional<AiProposal> findByIdAndProjectIdAndUserId(UUID id, Long projectId, Long userId);

    /**
     * The same, locked until the transaction ends, so a proposal is applied or cancelled once. Take the
     * project row lock first when both are needed (docs/ai-docs.md §15.8).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from AiProposal p where p.id = :id and p.projectId = :projectId and p.userId = :userId")
    Optional<AiProposal> lockByIdAndProjectIdAndUserId(@Param("id") UUID id, @Param("projectId") Long projectId,
                                                       @Param("userId") Long userId);

    /** Stores the status that reads already show for proposals past their seven days. */
    @Modifying
    @Query("""
            update AiProposal p set p.status = team.sprintory_backend.ai.agent.models.ProposalStatus.EXPIRED
            where p.status = team.sprintory_backend.ai.agent.models.ProposalStatus.PENDING and p.expiresAt <= :now
            """)
    int expire(@Param("now") Instant now);
}
