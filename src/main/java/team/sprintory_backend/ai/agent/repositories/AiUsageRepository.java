package team.sprintory_backend.ai.agent.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import team.sprintory_backend.ai.agent.models.AiUsage;

import java.time.Instant;

public interface AiUsageRepository extends JpaRepository<AiUsage, Long> {

    /** Prompt + completion tokens of one workspace since {@code from} (the start of the UTC month). */
    @Query("select coalesce(sum(u.promptTokens + u.completionTokens), 0) from AiUsage u "
            + "where u.workspaceId = :workspaceId and u.createdAt >= :from")
    long tokensOfWorkspaceSince(Long workspaceId, Instant from);

    /** Prompt + completion tokens of the whole server since {@code from}. */
    @Query("select coalesce(sum(u.promptTokens + u.completionTokens), 0) from AiUsage u where u.createdAt >= :from")
    long tokensSince(Instant from);
}
