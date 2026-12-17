package team.sprintory_backend.attachment.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import team.sprintory_backend.attachment.dto.AttachProjectFileRequest;
import team.sprintory_backend.slack.services.SlackFileQueue;
import team.sprintory_backend.attachment.dto.AttachProjectFileResponse;
import team.sprintory_backend.attachment.dto.AttachmentFile;
import team.sprintory_backend.attachment.dto.AttachmentResponse;
import team.sprintory_backend.attachment.dto.ProjectFileOrder;
import team.sprintory_backend.attachment.dto.ProjectFileResponse;
import team.sprintory_backend.attachment.dto.ProjectFileTask;
import team.sprintory_backend.attachment.dto.UpdateProjectFileRequest;
import team.sprintory_backend.attachment.models.TaskProjectFile;
import team.sprintory_backend.attachment.models.TaskProjectFileId;
import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.attachment.exceptions.FileTooLargeException;
import team.sprintory_backend.attachment.exceptions.TooManyFilesException;
import team.sprintory_backend.attachment.models.AttachmentType;
import team.sprintory_backend.attachment.models.ProjectFile;
import team.sprintory_backend.attachment.services.FileUploads.PreparedFile;
import team.sprintory_backend.attachment.models.TaskAttachment;
import team.sprintory_backend.attachment.repositories.ProjectFileRepository;
import team.sprintory_backend.attachment.repositories.TaskAttachmentRepository;
import team.sprintory_backend.attachment.repositories.TaskProjectFileRepository;
import team.sprintory_backend.attachment.storage.AttachmentStorage;
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.common.dto.UserRef;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.task.services.TaskStatusHistoryService;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.services.WorkspaceAccess;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * Files attached to tasks (R25, PMP-141; contract docs/attachments-docs.md) and files of the
 * whole project, which tasks reuse (docs/project-files-docs.md).
 *
 * <p>Listing and downloading need VIEW_WORK; uploading, and deleting one's own attachment, need
 * EDIT_TASKS in an active workspace; deleting anyone's needs MODERATE_COMMENTS (the Project
 * Manager). An upload is all or nothing: every file is checked, typed from its content and
 * compressed in a temporary file first, and only then are the files stored and the rows saved.
 * If the transaction rolls back after that, the stored files are deleted again.
 */
@Service
@RequiredArgsConstructor
public class AttachmentService {

    public static final int MAX_FILES = 5;
    public static final long MAX_FILE_BYTES = 20L * 1024 * 1024;
    /** Also the answer to the servlet's own multipart limit (see ExceptionHandler). */
    public static final String FILE_TOO_LARGE = "File too large (max 20 MB).";

    private final ProjectAccess projectAccess;
    private final TaskRepository taskRepository;
    private final TaskAttachmentRepository attachmentRepository;
    private final FileUploads uploads;
    private final AttachmentStorage storage;
    private final TaskStatusHistoryService history;
    private final ProjectFileRepository projectFileRepository;
    private final TaskProjectFileRepository taskProjectFileRepository;
    private final AuditLogService audit;
    private final SprintRepository sprintRepository;
    private final SlackFileQueue slackFiles;

    /**
     * The task's live attachments and the project files attached to it, newest first by when
     * each was added to the task (docs/project-files-docs.md §3.9).
     */
    @Transactional(readOnly = true)
    public List<AttachmentResponse> list(User user, Long projectId, Long taskId) {
        ProjectAccessResult access = projectAccess.require(projectId, user, ProjectPermission.VIEW_WORK);
        requireTask(projectId, taskId);
        List<AttachmentResponse> items = new ArrayList<>();
        for (TaskAttachment attachment : attachmentRepository.findByTaskIdOrderByCreatedAtDescIdDesc(taskId)) {
            items.add(response(attachment, access, user));
        }
        for (TaskProjectFile link : taskProjectFileRepository.findByTaskIdWithFile(taskId)) {
            items.add(linkResponse(link, access));
        }
        // Stable: attachments added at the same moment keep their newest-id-first order.
        items.sort(Comparator.comparing(AttachmentResponse::uploadedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return items;
    }

    /**
     * Attaches one to {@value #MAX_FILES} files to the task, in the order sent. One
     * {@code ATTACHMENT_ADDED} history entry is written per file. Nobody is notified.
     */
    @Transactional
    public List<AttachmentResponse> upload(User user, Long projectId, Long taskId, List<MultipartFile> files) {
        ProjectAccessResult access = projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_TASKS);
        Task task = requireTask(projectId, taskId);
        return storeAll(files, (file, key) -> {
            TaskAttachment attachment = attachmentRepository.save(TaskAttachment.builder()
                    .task(task)
                    .uploader(user)
                    .fileName(file.name())
                    .fileType(file.type())
                    .sizeBytes(file.storedSize())
                    .originalSizeBytes(file.originalSize())
                    .storageKey(key)
                    .build());
            history.recordAttachmentAdded(task, attachment, user);
            return response(attachment, access, user);
        });
    }

    /** The file for a download (§3.4). */
    @Transactional(readOnly = true)
    public AttachmentFile download(User user, Long attachmentId) {
        return open(user, attachmentId, false);
    }

    /** The image for an inline preview (§3.5); anything that is not an image is not found. */
    @Transactional(readOnly = true)
    public AttachmentFile preview(User user, Long attachmentId) {
        return open(user, attachmentId, true);
    }

    /**
     * Soft delete by the uploader (with EDIT_TASKS) or the Project Manager (MODERATE_COMMENTS),
     * in an active workspace. The file stays on disk until the nightly clean-up; the task's
     * history records the file name.
     */
    @Transactional
    public void delete(User user, Long attachmentId) {
        TaskAttachment attachment = requireAttachment(attachmentId);
        Task task = attachment.getTask();
        ProjectAccessResult access = requireAccess(task, user);
        if (!mayDelete(attachment, access, user)) {
            throw new AccessDeniedException("Only the uploader or the Project Manager can delete an attachment.");
        }
        projectAccess.requireWritable(access);

        attachment.setDeletedAt(Instant.now());
        attachment.setDeletedById(user.getId());
        attachmentRepository.save(attachment);
        history.recordAttachmentRemoved(task, attachment, user);
    }

    // --- project files (docs/project-files-docs.md) ---

    /** The Files tab: live files, searched by name, in the chosen order (§3.1). */
    @Transactional(readOnly = true)
    public PageResponse<ProjectFileResponse> listProjectFiles(User user, Long projectId, String q,
                                                             ProjectFileOrder order, Pageable pageable) {
        ProjectAccessResult access = projectAccess.require(projectId, user, ProjectPermission.VIEW_WORK);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), order.sort());
        Page<ProjectFile> page = q == null || q.isBlank()
                ? projectFileRepository.findByProjectId(projectId, sorted)
                : projectFileRepository.findByProjectIdAndFileNameContainingIgnoreCase(projectId, q.trim(), sorted);
        Map<Long, Long> counts = taskCounts(page.getContent());
        return PageResponse.from(page.map(file ->
                projectFileResponse(file, counts.getOrDefault(file.getId(), 0L), access, user)));
    }

    /** Adds one to {@value #MAX_FILES} files to the project, as a task upload (§3.2). Nothing is audited. */
    @Transactional
    public List<ProjectFileResponse> uploadProjectFiles(User user, Long projectId, List<MultipartFile> files) {
        ProjectAccessResult access = projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_TASKS);
        return storeAll(files, (file, key) -> {
            ProjectFile saved = projectFileRepository.save(ProjectFile.builder()
                    .project(access.project())
                    .uploader(user)
                    .fileName(file.name())
                    .fileType(file.type())
                    .sizeBytes(file.storedSize())
                    .originalSizeBytes(file.originalSize())
                    .storageKey(key)
                    .build());
            // No Slack HTTP here: the source record and outbox commit or roll back together.
            slackFiles.enqueue(projectId, saved.getId());
            return projectFileResponse(saved, 0, access, user);
        });
    }

    /** Rename and describe (§3.3); a new name always keeps an extension of the file's type. */
    @Transactional
    public ProjectFileResponse updateProjectFile(User user, Long fileId, UpdateProjectFileRequest request) {
        LockedFile editable = editableProjectFile(user, fileId);
        ProjectFile file = editable.file();
        if (request.fileName() != null) {
            String name = AttachmentFileNames.displayName(request.fileName());
            file.setFileName(AttachmentFileNames.forType(name, file.getFileType()));
        }
        if (request.clearDescription()) {
            file.setDescription(null);
        } else if (request.description() != null) {
            file.setDescription(request.description().isBlank() ? null : request.description().strip());
        }
        projectFileRepository.save(file);
        return projectFileResponse(file, taskCounts(List.of(file)).getOrDefault(fileId, 0L), editable.access(), user);
    }

    /**
     * Soft delete (§3.4): the file leaves every task it was attached to, with a history entry on
     * each live one, and the delete is audited. The stored file goes with the nightly clean-up.
     */
    @Transactional
    public void deleteProjectFile(User user, Long fileId) {
        LockedFile editable = editableProjectFile(user, fileId);
        ProjectFile file = editable.file();
        for (Task task : taskProjectFileRepository.findLiveTasksOf(fileId)) {
            history.recordProjectFileDetached(task, file, user);
        }
        taskProjectFileRepository.deleteByFileId(fileId);
        file.setDeletedAt(Instant.now());
        file.setDeletedById(user.getId());
        projectFileRepository.save(file);
        Project project = editable.access().project();
        slackFiles.sourceDeleted(project.getId(), fileId);
        audit.record(project.getWorkspace(), user, AuditAction.PROJECT_FILE_DELETED,
                AuditTarget.projectFile(file), project);
    }

    /** The file for a download (§3.5). */
    @Transactional(readOnly = true)
    public AttachmentFile downloadProjectFile(User user, Long fileId) {
        return openProjectFile(user, fileId, false);
    }

    /** The image for an inline preview (§3.5); anything that is not an image is not found. */
    @Transactional(readOnly = true)
    public AttachmentFile previewProjectFile(User user, Long fileId) {
        return openProjectFile(user, fileId, true);
    }

    private AttachmentFile openProjectFile(User user, Long fileId, boolean imagesOnly) {
        ProjectFile file = projectFileRepository.findById(fileId).orElseThrow(AttachmentService::projectFileNotFound);
        requireProjectFileAccess(file.getProject().getId(), user);
        AttachmentType type = file.getFileType();
        if (imagesOnly && !type.isImage()) {
            throw projectFileNotFound();
        }
        return new AttachmentFile(file.getFileName(), type.mimeType(), file.getSizeBytes(),
                storage.load(file.getStorageKey()));
    }

    /** The live tasks and subtasks the file is attached to, by key number (§3.6). */
    @Transactional(readOnly = true)
    public List<ProjectFileTask> projectFileTasks(User user, Long fileId) {
        ProjectFile file = projectFileRepository.findById(fileId).orElseThrow(AttachmentService::projectFileNotFound);
        requireProjectFileAccess(file.getProject().getId(), user);
        return taskProjectFileRepository.findLiveTasksOf(fileId).stream()
                .map(task -> new ProjectFileTask(task.getId(), task.getKey(), task.getTitle(),
                        task.getParent() == null ? null : task.getParent().getId()))
                .toList();
    }

    /**
     * Attaches the file to a sprint's top-level tasks as they are now, or to chosen tasks and
     * subtasks (§3.7). All or nothing; tasks that already have it are skipped and counted.
     */
    @Transactional
    public AttachProjectFileResponse attachProjectFile(User user, Long fileId, AttachProjectFileRequest request) {
        LockedFile locked = lockedProjectFile(user, fileId);
        Long projectId = locked.access().project().getId();
        List<Task> tasks;
        if (request.sprintId() != null) {
            Sprint sprint = sprintRepository.findById(request.sprintId())
                    .filter(found -> found.getProject().getId().equals(projectId))
                    .orElseThrow(() -> new ResourceNotFoundException("Sprint not found."));
            if (sprint.getStatus().isEnded()) {
                throw new SprintConflictException("This sprint has ended.");
            }
            tasks = taskRepository.findBySprintIdAndParentIsNullOrderBySprintPositionAscIdAsc(sprint.getId());
        } else {
            Set<Long> ids = new LinkedHashSet<>(request.taskIds());
            tasks = taskRepository.findByProjectIdAndIdIn(projectId, ids);
            if (tasks.size() != ids.size()) {
                throw new BadRequestException("Some tasks are not in this project.");
            }
        }
        if (tasks.isEmpty()) {
            return new AttachProjectFileResponse(0, 0);
        }
        Set<Long> already = new HashSet<>(
                taskProjectFileRepository.findLinkedTaskIds(fileId, tasks.stream().map(Task::getId).toList()));
        Instant now = Instant.now();
        int attached = 0;
        for (Task task : tasks) {
            if (!already.contains(task.getId())) {
                taskProjectFileRepository.save(new TaskProjectFile(task, locked.file(), user, now));
                history.recordProjectFileAttached(task, locked.file(), user);
                attached++;
            }
        }
        return new AttachProjectFileResponse(attached, already.size());
    }

    /** Removes the file from one task only; the project file stays (§3.8). */
    @Transactional
    public void detachProjectFile(User user, Long fileId, Long taskId) {
        LockedFile locked = lockedProjectFile(user, fileId);
        Task task = requireTask(locked.access().project().getId(), taskId);
        TaskProjectFile link = taskProjectFileRepository.findById(new TaskProjectFileId(taskId, fileId))
                .orElseThrow(() -> new ResourceNotFoundException("This file is not attached to the task."));
        taskProjectFileRepository.delete(link);
        history.recordProjectFileDetached(task, locked.file(), user);
    }

    /** A project file locked for a change, with the caller's access to its project. */
    private record LockedFile(ProjectFile file, ProjectAccessResult access) {
    }

    /**
     * EDIT_TASKS in an active project and workspace, then the file's row lock. The project's
     * lifecycle lock comes first, then the file's, so a rename, a delete and an attach never
     * overwrite each other.
     */
    private LockedFile lockedProjectFile(User user, Long fileId) {
        Long projectId = projectFileRepository.findProjectIdById(fileId)
                .orElseThrow(AttachmentService::projectFileNotFound);
        ProjectAccessResult access = requireProjectFileAccess(projectId, user);
        if (!access.can(ProjectPermission.EDIT_TASKS)) {
            throw new AccessDeniedException("Project permission required: " + ProjectPermission.EDIT_TASKS);
        }
        projectAccess.requireWritable(access);
        ProjectFile file = projectFileRepository.lockById(fileId).orElseThrow(AttachmentService::projectFileNotFound);
        return new LockedFile(file, access);
    }

    /** For rename, description and delete: also the uploader, or MODERATE_COMMENTS (the PM). */
    private LockedFile editableProjectFile(User user, Long fileId) {
        LockedFile locked = lockedProjectFile(user, fileId);
        if (!mayEdit(locked.file(), locked.access(), user)) {
            throw new AccessDeniedException("Only the uploader or the Project Manager can change a project file.");
        }
        return locked;
    }

    /** VIEW_WORK in the file's project; someone who cannot see the project gets the file's 404. */
    private ProjectAccessResult requireProjectFileAccess(Long projectId, User user) {
        try {
            return projectAccess.require(projectId, user, ProjectPermission.VIEW_WORK);
        } catch (ResourceNotFoundException e) {
            throw projectFileNotFound();
        }
    }

    private static ResourceNotFoundException projectFileNotFound() {
        return new ResourceNotFoundException("Project file not found.");
    }

    private static boolean mayEdit(ProjectFile file, ProjectAccessResult access, User user) {
        return access.can(ProjectPermission.MODERATE_COMMENTS)
                || file.isUploadedBy(user) && access.can(ProjectPermission.EDIT_TASKS);
    }

    /** How many live tasks each file is attached to, in one query. */
    private Map<Long, Long> taskCounts(List<ProjectFile> files) {
        if (files.isEmpty()) {
            return Map.of();
        }
        return taskProjectFileRepository.countLiveTasks(files.stream().map(ProjectFile::getId).toList()).stream()
                .collect(Collectors.toMap(TaskProjectFileRepository.FileTaskCount::getFileId,
                        TaskProjectFileRepository.FileTaskCount::getTasks));
    }

    private static ProjectFileResponse projectFileResponse(ProjectFile file, long taskCount,
                                                           ProjectAccessResult access, User user) {
        AttachmentType type = file.getFileType();
        String downloadUrl = "/api/v1/project-files/" + file.getId();
        return new ProjectFileResponse(
                file.getId(),
                file.getFileName(),
                file.getDescription(),
                type.mimeType(),
                file.getSizeBytes(),
                type.isImage(),
                UserRef.of(file.getUploader()),
                toInstant(file.getCreatedAt()),
                downloadUrl,
                type.isImage() ? downloadUrl + "/preview" : null,
                taskCount,
                !archived(access) && mayEdit(file, access, user));
    }

    // --- download steps ---

    private AttachmentFile open(User user, Long attachmentId, boolean imagesOnly) {
        TaskAttachment attachment = requireAttachment(attachmentId);
        requireAccess(attachment.getTask(), user);
        AttachmentType type = attachment.getFileType();
        if (imagesOnly && !type.isImage()) {
            throw attachmentNotFound();
        }
        return new AttachmentFile(attachment.getFileName(), type.mimeType(), attachment.getSizeBytes(),
                storage.load(attachment.getStorageKey()));
    }

    /** Missing, deleted, and on a deleted task all give the same 404. */
    private TaskAttachment requireAttachment(Long attachmentId) {
        return attachmentRepository.findLiveWithTaskById(attachmentId).orElseThrow(AttachmentService::attachmentNotFound);
    }

    /**
     * VIEW_WORK in the attachment's project. Someone who cannot see the project gets the same
     * 404 as for a missing attachment, so ids reveal nothing; a workspace admin who is not in
     * the project gets 403, as on every task endpoint.
     */
    private ProjectAccessResult requireAccess(Task task, User user) {
        try {
            return projectAccess.require(task.getProject().getId(), user, ProjectPermission.VIEW_WORK);
        } catch (ResourceNotFoundException e) {
            throw attachmentNotFound();
        }
    }

    private static ResourceNotFoundException attachmentNotFound() {
        return new ResourceNotFoundException("Attachment not found.");
    }

    // --- upload steps ---

    /**
     * All or nothing: checks every file, prepares them all in temporary files, and only then
     * stores each one and saves its row with {@code save(file, storageKey)}.
     */
    private <T> List<T> storeAll(List<MultipartFile> files, BiFunction<PreparedFile, String, T> save) {
        checkCountAndSizes(files);
        List<PreparedFile> prepared = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                prepared.add(uploads.prepareFile(file));
            }
            List<T> saved = new ArrayList<>();
            for (PreparedFile file : prepared) {
                saved.add(save.apply(file, uploads.store(file)));
            }
            return saved;
        } finally {
            // Stored files were moved away already; this removes what a refusal or failure left.
            prepared.forEach(uploads::discard);
        }
    }

    /** The checks that need no disk work, for every file before any is written. */
    private static void checkCountAndSizes(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new BadRequestException("Choose at least one file to upload.");
        }
        if (files.size() > MAX_FILES) {
            throw new TooManyFilesException("You can upload at most " + MAX_FILES + " files at once.");
        }
        for (MultipartFile file : files) {
            if (file.isEmpty()) {
                throw new BadRequestException(AttachmentFileNames.displayName(file.getOriginalFilename()) + " is empty.");
            }
            if (file.getSize() > MAX_FILE_BYTES) {
                throw new FileTooLargeException(FILE_TOO_LARGE);
            }
        }
    }

    // --- rules ---

    private static boolean mayDelete(TaskAttachment attachment, ProjectAccessResult access, User user) {
        return access.can(ProjectPermission.MODERATE_COMMENTS)
                || attachment.isUploadedBy(user) && access.can(ProjectPermission.EDIT_TASKS);
    }

    /** Missing, deleted and other projects' tasks all give the same 404. */
    private Task requireTask(Long projectId, Long taskId) {
        return taskRepository.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }

    // --- responses ---

    private static AttachmentResponse response(TaskAttachment attachment, ProjectAccessResult access, User user) {
        AttachmentType type = attachment.getFileType();
        User uploader = attachment.getUploader();
        String downloadUrl = "/api/v1/attachments/" + attachment.getId();
        return new AttachmentResponse(
                attachment.getId(),
                attachment.getTask().getId(),
                AttachmentResponse.Source.TASK,
                attachment.getFileName(),
                null,
                type.mimeType(),
                attachment.getSizeBytes(),
                type.isImage(),
                uploader == null ? null : new AttachmentResponse.Uploader(uploader.getId(), AuditTarget.displayName(uploader)),
                toInstant(attachment.getCreatedAt()),
                downloadUrl,
                type.isImage() ? downloadUrl + "/preview" : null,
                !archived(access) && mayDelete(attachment, access, user));
    }

    /** A project file on a task's list: who attached it and when; {@code canDelete} = may detach. */
    private static AttachmentResponse linkResponse(TaskProjectFile link, ProjectAccessResult access) {
        ProjectFile file = link.getProjectFile();
        AttachmentType type = file.getFileType();
        User linkedBy = link.getLinkedBy();
        String downloadUrl = "/api/v1/project-files/" + file.getId();
        return new AttachmentResponse(
                file.getId(),
                link.getId().getTaskId(),
                AttachmentResponse.Source.PROJECT,
                file.getFileName(),
                file.getDescription(),
                type.mimeType(),
                file.getSizeBytes(),
                type.isImage(),
                linkedBy == null ? null : new AttachmentResponse.Uploader(linkedBy.getId(), AuditTarget.displayName(linkedBy)),
                link.getLinkedAt(),
                downloadUrl,
                type.isImage() ? downloadUrl + "/preview" : null,
                !archived(access) && access.can(ProjectPermission.EDIT_TASKS));
    }

    private static boolean archived(ProjectAccessResult access) {
        return (access.project() != null && access.project().getLifecycleStatus() != team.sprintory_backend.project.models.ProjectLifecycleState.ACTIVE)
                || (access.workspaceMember() != null && access.workspaceMember().getWorkspace().isArchived());
    }

    /** The audit columns are local date-times written in the server's zone. */
    private static Instant toInstant(LocalDateTime time) {
        return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant();
    }
}