package team.sprintory_backend.attachment.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.attachment.models.ProjectFile;

import java.time.Instant;
import java.util.Optional;

/** Deleted files are never returned: {@code ProjectFile} carries {@code @SQLRestriction}. */
@Repository
public interface ProjectFileRepository extends JpaRepository<ProjectFile, Long> {

    /** Minimal internal metadata for Slack delivery. The entity restriction excludes deleted files. */
    interface SlackSourceMetadata {
        String getFileName();
        Long getSizeBytes();
        String getStorageKey();
    }

    @Transactional(readOnly = true)
    @Query("select f.fileName as fileName, f.sizeBytes as sizeBytes, f.storageKey as storageKey "
            + "from ProjectFile f where f.project.id = :projectId and f.id = :fileId")
    Optional<SlackSourceMetadata> findSlackSource(@Param("projectId") Long projectId, @Param("fileId") Long fileId);

    /** The Files tab (docs/project-files-docs.md §3.1); the order comes in the pageable. */
    @EntityGraph(attributePaths = "uploader")
    Page<ProjectFile> findByProjectId(Long projectId, Pageable pageable);

    /** The Files tab with a name search; the LIKE wildcards in {@code q} are escaped. */
    @EntityGraph(attributePaths = "uploader")
    Page<ProjectFile> findByProjectIdAndFileNameContainingIgnoreCase(Long projectId, String q, Pageable pageable);

    /** The project of a live file, to check access before locking anything. */
    @Query("select f.project.id from ProjectFile f where f.id = :id")
    Optional<Long> findProjectIdById(@Param("id") Long id);

    /**
     * A live file, locked until the transaction ends, so a rename, a delete and an attach never
     * overwrite each other. Take it after the project's lifecycle lock (project → file).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from ProjectFile f where f.id = :id")
    Optional<ProjectFile> lockById(@Param("id") Long id);

    /**
     * Nightly clean-up: removes the rows of files deleted before the cutoff; their stored files
     * then have no row. Native on purpose: it must see soft-deleted rows.
     */
    @Modifying
    @Transactional
    @Query(value = "delete from project_files where deleted_at < :cutoff", nativeQuery = true)
    int deleteDeletedBefore(@Param("cutoff") Instant cutoff);
}
