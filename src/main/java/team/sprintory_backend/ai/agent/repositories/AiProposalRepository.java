package team.sprintory_backend.ai.agent.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.ai.agent.models.AiProposal;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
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

    /** The proposals behind several chat messages, oldest first; other people's ids are left out. */
    List<AiProposal> findByIdInAndProjectIdAndUserIdOrderByCreatedAt(Collection<UUID> ids, Long projectId,
                                                                     Long userId);

    /**
     * Expires what a conversation's messages proposed, before it is deleted (docs/ai-docs.md §14.3). One
     * statement, so a proposal applied or cancelled at the same time keeps that status.
     */
    @Modifying
    @Query(value = """
            update ai_proposals set status = 'EXPIRED'
            where status = 'PENDING' and id in (
                select cast(proposal.id as uuid) from ai_messages m
                cross join lateral jsonb_array_elements_text(cast(m.proposal_ids as jsonb)) as proposal(id)
                where m.conversation_id = :conversationId)
            """, nativeQuery = true)
    int expireOfConversation(@Param("conversationId") UUID conversationId);

    /** Stores the status that reads already show for proposals past their seven days. */
    @Modifying
    @Query("""
            update AiProposal p set p.status = team.sprintory_backend.ai.agent.models.ProposalStatus.EXPIRED
            where p.status = team.sprintory_backend.ai.agent.models.ProposalStatus.PENDING and p.expiresAt <= :now
            """)
    int expire(@Param("now") Instant now);
}
