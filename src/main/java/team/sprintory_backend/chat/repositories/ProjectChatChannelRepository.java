package team.sprintory_backend.chat.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.chat.models.ProjectChatChannel;
import java.util.Optional;

public interface ProjectChatChannelRepository extends JpaRepository<ProjectChatChannel, Long> {
    Optional<ProjectChatChannel> findByIdAndProjectId(Long id, Long projectId);
    Optional<ProjectChatChannel> findByProjectIdAndDefaultChannelTrue(Long projectId);
    boolean existsByIdAndProjectId(Long id, Long projectId);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM project_chat_channels
            WHERE project_id = :projectId AND lower(name) = lower(:name)
            AND (:excludedId = 0 OR id <> :excludedId))
            """, nativeQuery = true)
    boolean nameTaken(@Param("projectId") Long projectId, @Param("name") String name,
                      @Param("excludedId") long excludedId);
}
