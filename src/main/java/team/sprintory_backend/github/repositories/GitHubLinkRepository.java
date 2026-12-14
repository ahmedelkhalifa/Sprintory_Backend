package team.sprintory_backend.github.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.github.models.GitHubLink;
import team.sprintory_backend.github.models.GitHubLinkType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GitHubLinkRepository extends JpaRepository<GitHubLink, Long> {

    /** The existing link of this item on this task, to update instead of adding a second one. */
    Optional<GitHubLink> findByTaskIdAndTypeAndExternalId(Long taskId, GitHubLinkType type, String externalId);

    /** Every link of one GitHub item, on every task: a pull request event updates them all. */
    List<GitHubLink> findByTypeAndExternalId(GitHubLinkType type, String externalId);

    /** A task's GitHub section, newest first; the connection tells "Repository disconnected". */
    @Query(value = "select l from GitHubLink l join fetch l.connection where l.task.id = :taskId "
            + "order by l.occurredAt desc, l.id desc",
            countQuery = "select count(l) from GitHubLink l where l.task.id = :taskId")
    Page<GitHubLink> findPageByTask(@Param("taskId") Long taskId, Pageable pageable);

    /**
     * The board badge: for each of the tasks, its most recently changed pull request link (latest
     * {@code occurredAt}, then highest id). Tasks without one are left out. One query for a page.
     */
    @Query("select l from GitHubLink l where l.task.id in :taskIds "
            + "and l.type = team.sprintory_backend.github.models.GitHubLinkType.PULL_REQUEST "
            + "and not exists (select n.id from GitHubLink n where n.task = l.task "
            + "and n.type = team.sprintory_backend.github.models.GitHubLinkType.PULL_REQUEST "
            + "and (n.occurredAt > l.occurredAt or (n.occurredAt = l.occurredAt and n.id > l.id)))")
    List<GitHubLink> findLatestPullRequests(@Param("taskIds") Collection<Long> taskIds);
}
