package team.sprintory_backend.attachment.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import team.sprintory_backend.attachment.dto.ImageFile;
import team.sprintory_backend.attachment.services.FileUploads.PreparedFile;
import team.sprintory_backend.attachment.storage.AttachmentStorage;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;
import team.sprintory_backend.workspace.services.WorkspaceAccess;

/**
 * User avatars, project logos and workspace logos (docs/images-docs.md). Each is one key column
 * pointing at a WebP in the attachment storage. Replacing or removing a picture only changes
 * the column, through an update query so no other save can write back a stale key; the nightly
 * clean-up deletes the file nothing points at any more.
 *
 * <p>Every read answers the same 404 "Image not found." for "no picture" and "not allowed to
 * see its owner", so these URLs never reveal whether a user, project or workspace exists.
 */
@Service
@RequiredArgsConstructor
public class ImageService {

    public static final long MAX_BYTES = 5L * 1024 * 1024;
    public static final String TOO_LARGE = "Image too large (max 5 MB).";
    /** The long side of every stored picture, in pixels. */
    public static final int MAX_SIDE = 512;

    private final FileUploads uploads;
    private final AttachmentStorage storage;
    private final ProjectAccess projectAccess;
    private final WorkspaceAccess workspaceAccess;
    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;

    // --- avatars: only one's own is changed; seen by people sharing a workspace (§3.1, §3.2) ---

    @Transactional
    public void setAvatar(User user, MultipartFile file) {
        userRepository.setAvatarKey(user.getId(), store(file));
    }

    @Transactional
    public void removeAvatar(User user) {
        userRepository.setAvatarKey(user.getId(), null);
    }

    @Transactional(readOnly = true)
    public ImageFile avatar(User viewer, Long userId) {
        if (!viewer.getId().equals(userId) && !workspaceMemberRepository.shareWorkspace(viewer.getId(), userId)) {
            throw imageNotFound();
        }
        return open(userRepository.findById(userId).map(User::getAvatarKey).orElse(null));
    }

    // --- project logos: EDIT_SETTINGS on an active project; seen by whoever sees the project (§3.3) ---

    @Transactional
    public void setProjectLogo(User user, Long projectId, MultipartFile file) {
        projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_SETTINGS);
        projectRepository.setLogoKey(projectId, store(file));
    }

    @Transactional
    public void removeProjectLogo(User user, Long projectId) {
        projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_SETTINGS);
        projectRepository.setLogoKey(projectId, null);
    }

    @Transactional(readOnly = true)
    public ImageFile projectLogo(User user, Long projectId) {
        try {
            return open(projectAccess.requireVisible(projectId, user).project().getLogoKey());
        } catch (ResourceNotFoundException e) {
            throw imageNotFound();
        }
    }

    // --- workspace logos: admins of an active workspace; seen by its members (§3.4) ---

    @Transactional
    public void setWorkspaceLogo(User user, Long workspaceId, MultipartFile file) {
        workspaceAccess.requireActiveAdmin(workspaceId, user);
        workspaceRepository.setLogoKey(workspaceId, store(file));
    }

    @Transactional
    public void removeWorkspaceLogo(User user, Long workspaceId) {
        workspaceAccess.requireActiveAdmin(workspaceId, user);
        workspaceRepository.setLogoKey(workspaceId, null);
    }

    @Transactional(readOnly = true)
    public ImageFile workspaceLogo(User user, Long workspaceId) {
        try {
            return open(workspaceAccess.requireMember(workspaceId, user).getWorkspace().getLogoKey());
        } catch (ResourceNotFoundException e) {
            throw imageNotFound();
        }
    }

    // --- steps ---

    /** Checks, converts and stores the picture; the stored file is deleted again on a rollback. */
    private String store(MultipartFile file) {
        PreparedFile prepared = uploads.preparePicture(file, MAX_BYTES, TOO_LARGE, MAX_SIDE);
        try {
            return uploads.store(prepared);
        } finally {
            uploads.discard(prepared);
        }
    }

    private ImageFile open(String key) {
        if (key == null) {
            throw imageNotFound();
        }
        return new ImageFile(key, storage.load(key));
    }

    private static ResourceNotFoundException imageNotFound() {
        return new ResourceNotFoundException("Image not found.");
    }
}
