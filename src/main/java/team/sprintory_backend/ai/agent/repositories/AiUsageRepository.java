package team.sprintory_backend.ai.agent.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import team.sprintory_backend.ai.agent.models.AiUsage;

import java.time.Instant;
import java.util.List;

public interface AiUsageRepository extends JpaRepository<AiUsage, Long> {

    /** One project's or person's usage; {@code name} is null when the project or account was deleted. */
    interface UsageRow {
        Long getId();
        String getName();
        long getCalls();
        long getPromptTokens();
        long getCompletionTokens();
    }

    /** Usage per project of one workspace since {@code from}, highest total first. */
    @Query("select u.projectId as id, p.name as name, count(u) as calls, sum(u.promptTokens) as promptTokens, "
            + "sum(u.completionTokens) as completionTokens from AiUsage u left join Project p on p.id = u.projectId "
            + "where u.workspaceId = :workspaceId and u.createdAt >= :from group by u.projectId, p.name "
            + "order by sum(u.promptTokens + u.completionTokens) desc, u.projectId")
    List<UsageRow> byProjectSince(Long workspaceId, Instant from);

    /** Usage per person of one workspace since {@code from}, highest total first. */
    @Query("select u.userId as id, concat(p.firstName, ' ', p.lastName) as name, count(u) as calls, "
            + "sum(u.promptTokens) as promptTokens, sum(u.completionTokens) as completionTokens "
            + "from AiUsage u left join User p on p.id = u.userId "
            + "where u.workspaceId = :workspaceId and u.createdAt >= :from "
            + "group by u.userId, p.firstName, p.lastName "
            + "order by sum(u.promptTokens + u.completionTokens) desc, u.userId")
    List<UsageRow> byUserSince(Long workspaceId, Instant from);

    /** Prompt + completion tokens of one workspace since {@code from} (the start of the UTC month). */
    @Query("select coalesce(sum(u.promptTokens + u.completionTokens), 0) from AiUsage u "
            + "where u.workspaceId = :workspaceId and u.createdAt >= :from")
    long tokensOfWorkspaceSince(Long workspaceId, Instant from);

    /** Prompt + completion tokens of the whole server since {@code from}. */
    @Query("select coalesce(sum(u.promptTokens + u.completionTokens), 0) from AiUsage u where u.createdAt >= :from")
    long tokensSince(Instant from);
}
