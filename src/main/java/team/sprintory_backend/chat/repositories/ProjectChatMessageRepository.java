package team.sprintory_backend.chat.repositories;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import team.sprintory_backend.chat.models.ProjectChatMessage;
import java.util.List;
import java.util.Optional;

public interface ProjectChatMessageRepository extends JpaRepository<ProjectChatMessage, Long> {
    List<ProjectChatMessage> findByChannelIdOrderByIdDesc(Long channelId, Pageable pageable);
    List<ProjectChatMessage> findByChannelIdAndIdLessThanOrderByIdDesc(Long channelId, Long before, Pageable pageable);
    List<ProjectChatMessage> findByChannelIdAndIdLessThanEqualOrderByIdDesc(Long channelId, Long at, Pageable pageable);
    Optional<ProjectChatMessage> findByIdAndProjectIdAndChannelId(Long id, Long projectId, Long channelId);
}
