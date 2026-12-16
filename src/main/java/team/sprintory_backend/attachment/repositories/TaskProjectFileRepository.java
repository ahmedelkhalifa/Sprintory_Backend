package team.sprintory_backend.attachment.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.attachment.models.TaskProjectFile;
import team.sprintory_backend.attachment.models.TaskProjectFileId;
import team.sprintory_backend.task.models.Task;

import java.util.Collection;
import java.util.List;

/**
 * Project files attached to tasks. Queries that name tasks filter {@code deletedAt} themselves
 * rather than rely on the task's {@code @SQLRestriction} through a join.
 */
@Repository
public interface TaskProjectFileRepository extends JpaRepository<TaskProjectFile, TaskProjectFileId> {

    /** The files attached to a task, with the file and who attached it, for its attachments list. */
    @Query("select l from TaskProjectFile l join fetch l.projectFile left join fetch l.linkedBy "
            + "where l.id.taskId = :taskId")
    List<TaskProjectFile> findByTaskIdWithFile(@Param("taskId") Long taskId);

    /** The live tasks and subtasks a file is attached to, by key number. */
    @Query("select t from TaskProjectFile l join l.task t "
            + "where l.id.projectFileId = :fileId and t.deletedAt is null order by t.number")
    List<Task> findLiveTasksOf(@Param("fileId") Long fileId);

    /** How many live tasks each of the files is attached to; files with none are left out. */
    @Query("select l.id.projectFileId as fileId, count(l) as tasks from TaskProjectFile l join l.task t "
            + "where l.id.projectFileId in :fileIds and t.deletedAt is null group by l.id.projectFileId")
    List<FileTaskCount> countLiveTasks(@Param("fileIds") Collection<Long> fileIds);

    /** Which of the tasks already have the file, for a bulk attach. */
    @Query("select l.id.taskId from TaskProjectFile l "
            + "where l.id.projectFileId = :fileId and l.id.taskId in :taskIds")
    List<Long> findLinkedTaskIds(@Param("fileId") Long fileId, @Param("taskIds") Collection<Long> taskIds);

    /** Removes the file from every task, deleted ones included, when the file is deleted. */
    @Modifying
    @Query("delete from TaskProjectFile l where l.id.projectFileId = :fileId")
    int deleteByFileId(@Param("fileId") Long fileId);

    interface FileTaskCount {
        Long getFileId();

        long getTasks();
    }
}
