package team.sprintory_backend.github.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.github.models.GitHubRepositoryConnection;

import java.util.List;
import java.util.Optional;

public interface GitHubRepositoryConnectionRepository extends JpaRepository<GitHubRepositoryConnection, Long> {

    /**
     * The active connections of a repository, with project and workspace (key and read-only
     * state): every project a webhook delivery may concern. Usually one.
     */
    @Query("select c from GitHubRepositoryConnection c join fetch c.project p join fetch p.workspace "
            + "where c.githubRepositoryId = :repositoryId and c.disconnectedAt is null")
    List<GitHubRepositoryConnection> findActiveByRepository(@Param("repositoryId") Long repositoryId);

    /** Every connection of the project, disconnected ones included (the Integrations settings). */
    @Query("select c from GitHubRepositoryConnection c left join fetch c.connectedBy "
            + "where c.project.id = :projectId")
    List<GitHubRepositoryConnection> findAllByProject(@Param("projectId") Long projectId);

    long countByProjectIdAndDisconnectedAtIsNull(Long projectId);

    boolean existsByProjectIdAndGithubRepositoryIdAndDisconnectedAtIsNull(Long projectId, Long githubRepositoryId);

    Optional<GitHubRepositoryConnection> findByIdAndProjectIdAndDisconnectedAtIsNull(Long id, Long projectId);
}
