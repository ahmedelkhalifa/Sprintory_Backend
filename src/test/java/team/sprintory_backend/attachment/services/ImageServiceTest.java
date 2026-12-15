package team.sprintory_backend.attachment.services;

import com.luciad.imageio.webp.WebPImageReaderSpi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import team.sprintory_backend.attachment.dto.ImageFile;
import team.sprintory_backend.attachment.exceptions.FileTooLargeException;
import team.sprintory_backend.attachment.exceptions.FileTypeNotAllowedException;
import team.sprintory_backend.attachment.storage.LocalAttachmentStorage;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;
import team.sprintory_backend.workspace.services.WorkspaceAccess;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * The rules of docs/images-docs.md. Access and repositories are mocked; the type check, the
 * WebP conversion and the disk storage are the real ones, on a temporary folder.
 */
class ImageServiceTest {

    private static final Long PROJECT_ID = 3L;

    @TempDir
    Path dir;

    private ProjectAccess projectAccess;
    private UserRepository users;
    private ProjectRepository projects;
    private WorkspaceMemberRepository members;
    private LocalAttachmentStorage storage;
    private ImageService service;

    private final User ada = User.builder().id(42L).firstName("Ada").lastName("Lovelace").build();
    private final User grace = User.builder().id(9L).firstName("Grace").lastName("Hopper").build();

    @BeforeEach
    void setUp() {
        projectAccess = mock(ProjectAccess.class);
        users = mock(UserRepository.class);
        projects = mock(ProjectRepository.class);
        members = mock(WorkspaceMemberRepository.class);
        storage = new LocalAttachmentStorage(dir.toString());
        FileUploads uploads = new FileUploads(new FileTypeDetector(),
                new ImageOptimizer(2560, 0.80f, 40_000_000L, 2), storage);
        service = new ImageService(uploads, storage, projectAccess, mock(WorkspaceAccess.class), users, projects,
                mock(WorkspaceRepository.class), members);
        // Storing registers a rollback clean-up, as inside the real transaction.
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void anAvatarIsSeenOnlyByPeopleSharingAWorkspace() throws IOException {
        service.setAvatar(grace, picture(png(64, 64)));
        String key = savedAvatarKey();
        grace.setAvatarKey(key);
        when(users.findById(9L)).thenReturn(Optional.of(grace));
        when(members.shareWorkspace(42L, 9L)).thenReturn(true);

        ImageFile image = service.avatar(ada, 9L);
        assertEquals(key, image.key());
        assertTrue(image.content().exists());

        User stranger = User.builder().id(77L).build();
        ResourceNotFoundException hidden = assertThrows(ResourceNotFoundException.class, () -> service.avatar(stranger, 9L));
        assertEquals("Image not found.", hidden.getMessage());

        when(users.findById(42L)).thenReturn(Optional.of(ada));
        assertThrows(ResourceNotFoundException.class, () -> service.avatar(ada, 42L), "no avatar of one's own yet");
    }

    @Test
    void aProjectLogoNeedsEditSettingsAndIsStoredAsASmallWebp() throws IOException {
        when(projectAccess.requireActive(PROJECT_ID, grace, ProjectPermission.EDIT_SETTINGS))
                .thenThrow(new AccessDeniedException("no EDIT_SETTINGS"));
        assertThrows(AccessDeniedException.class, () -> service.setProjectLogo(grace, PROJECT_ID, picture(png(64, 64))));
        verify(projects, never()).setLogoKey(anyLong(), any());

        service.setProjectLogo(ada, PROJECT_ID, picture(png(2000, 1000)));

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(projects).setLogoKey(eq(PROJECT_ID), key.capture());
        BufferedImage stored = readWebp(key.getValue());
        assertEquals(512, stored.getWidth(), "the long side is scaled to 512 px");
        assertEquals(256, stored.getHeight());
    }

    @Test
    void onlyReadablePngJpegOrWebpUpTo5MbIsAccepted() throws IOException {
        byte[] gif = "GIF89a\u0001\u0000\u0001\u0000".getBytes(StandardCharsets.ISO_8859_1);
        byte[] brokenPng = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0};

        assertThrows(FileTypeNotAllowedException.class, () -> service.setAvatar(ada, picture(gif)));
        assertThrows(FileTooLargeException.class,
                () -> service.setAvatar(ada, picture(new byte[(int) ImageService.MAX_BYTES + 1])));
        BadRequestException unreadable = assertThrows(BadRequestException.class, () -> service.setAvatar(ada, picture(brokenPng)));
        assertEquals("This image could not be read.", unreadable.getMessage());

        verify(users, never()).setAvatarKey(anyLong(), any());
        assertEquals(0, storage.storedFiles().count(), "nothing refused is stored");
    }

    private String savedAvatarKey() {
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(users).setAvatarKey(eq(9L), key.capture());
        return key.getValue();
    }

    private BufferedImage readWebp(String key) throws IOException {
        ImageReader reader = new WebPImageReaderSpi().createReaderInstance(null);
        try (InputStream in = storage.load(key).getInputStream();
             ImageInputStream images = ImageIO.createImageInputStream(in)) {
            reader.setInput(images);
            return reader.read(0);
        } finally {
            reader.dispose();
        }
    }

    private static MockMultipartFile picture(byte[] content) {
        return new MockMultipartFile("file", "picture.png", "image/png", content);
    }

    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, ((x * 255 / width) << 16) | ((y * 255 / height) << 8));
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
