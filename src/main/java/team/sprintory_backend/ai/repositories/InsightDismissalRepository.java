package team.sprintory_backend.ai.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.ai.models.InsightDismissal;
import team.sprintory_backend.ai.models.InsightDismissalId;
import java.util.List;

public interface InsightDismissalRepository extends JpaRepository<InsightDismissal, InsightDismissalId> {
    @Query("select d.id.insightKey from InsightDismissal d where d.id.userId = :userId and d.id.projectId = :projectId")
    List<String> keys(@Param("userId") long userId, @Param("projectId") long projectId);

    @Modifying
    @Query(value = """
            insert into ai_insight_dismissals(user_id, project_id, insight_key, dismissed_at)
            values (:userId, :projectId, :key, current_timestamp)
            on conflict (user_id, project_id, insight_key) do nothing
            """, nativeQuery = true)
    int dismiss(@Param("userId") long userId, @Param("projectId") long projectId, @Param("key") String key);

    @Modifying
    @Query("delete from InsightDismissal d where d.id.userId = :userId and d.id.projectId = :projectId and d.id.insightKey = :key")
    int undo(@Param("userId") long userId, @Param("projectId") long projectId, @Param("key") String key);
}
