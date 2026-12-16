package team.sprintory_backend.attachment.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import team.sprintory_backend.attachment.exceptions.FileTooLargeException;
import team.sprintory_backend.attachment.exceptions.FileTypeNotAllowedException;
import team.sprintory_backend.attachment.models.AttachmentType;
import team.sprintory_backend.attachment.storage.AttachmentStorage;
import team.sprintory_backend.exceptionHandler.BadRequestException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * The one way an uploaded file reaches storage: task attachments and project files
 * (docs/attachments-docs.md §3.1–3.2), avatars and logos (docs/images-docs.md §3).
 *
 * <p>A file is first copied into a temporary file, typed from its content and converted, and
 * only then stored. A stored file is deleted again when the transaction rolls back; a failed
 * deletion or an unknown outcome is left to the nightly clean-up. Callers delete the temporary
 * file with {@link #discard} in a {@code finally}.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class FileUploads {

    private final FileTypeDetector detector;
    private final ImageOptimizer optimizer;
    private final AttachmentStorage storage;

    /** One upload, checked and ready to store. */
    public record PreparedFile(String name, AttachmentType type, Path path, long storedSize, long originalSize) {
    }

    /**
     * A task attachment or project file: typed from its content and its name's extension, an
     * image compressed to WebP when that is smaller (the name then ends in {@code .webp}).
     */
    public PreparedFile prepareFile(MultipartFile file) {
        String name = AttachmentFileNames.displayName(file.getOriginalFilename());
        Path temp = storage.createTempFile();
        try {
            long originalSize = copy(file, temp, AttachmentService.MAX_FILE_BYTES, AttachmentService.FILE_TOO_LARGE);
            AttachmentType type = detector.detect(temp, name);

            Optional<Path> webp = optimizer.toWebp(temp, type);
            if (webp.isPresent()) {
                storage.deleteTemp(temp);
                temp = webp.get();
                type = AttachmentType.WEBP;
                name = AttachmentFileNames.withExtension(name, AttachmentType.WEBP.extensions().get(0));
            }
            return new PreparedFile(name, type, temp, Files.size(temp), originalSize);
        } catch (IOException e) {
            storage.deleteTemp(temp);
            throw new UncheckedIOException("Could not read the uploaded file.", e);
        } catch (RuntimeException e) {
            storage.deleteTemp(temp);
            throw e;
        }
    }

    /**
     * An avatar or logo: a PNG, JPEG or WebP by its content (the name is ignored), always
     * converted to WebP of at most {@code longSide} pixels; refused when that fails.
     */
    public PreparedFile preparePicture(MultipartFile file, long maxBytes, String tooLarge, int longSide) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose an image to upload.");
        }
        if (file.getSize() > maxBytes) {
            throw new FileTooLargeException(tooLarge);
        }
        Path temp = storage.createTempFile();
        try {
            long originalSize = copy(file, temp, maxBytes, tooLarge);
            AttachmentType type = detector.pictureType(temp).orElseThrow(() ->
                    new FileTypeNotAllowedException("Only PNG, JPEG and WebP images are allowed."));
            Path webp = optimizer.toPicture(temp, type, longSide).orElseThrow(() ->
                    new BadRequestException("This image could not be read."));
            storage.deleteTemp(temp);
            return new PreparedFile("image.webp", AttachmentType.WEBP, webp, Files.size(webp), originalSize);
        } catch (IOException e) {
            storage.deleteTemp(temp);
            throw new UncheckedIOException("Could not read the uploaded file.", e);
        } catch (RuntimeException e) {
            storage.deleteTemp(temp);
            throw e;
        }
    }

    /**
     * Stores the prepared file and returns its key. Must run inside the transaction that saves
     * the key: a confirmed rollback deletes the stored file again.
     */
    public String store(PreparedFile file) {
        String key = storage.store(file.path());
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                // An unknown commit outcome may actually have committed. Let the grace-period
                // cleanup reconcile against the database instead of risking live file loss.
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        storage.delete(key);
                    } catch (RuntimeException e) {
                        log.warn("Could not remove rolled-back file {}; scheduled cleanup will retry", key);
                    }
                }
            }
        });
        return key;
    }

    /** Deletes what is left of a prepared file; a stored one was moved away already. */
    public void discard(PreparedFile file) {
        storage.deleteTemp(file.path());
    }

    /** The size as uploaded; the size is checked again on the copy, which is what was received. */
    private static long copy(MultipartFile file, Path temp, long maxBytes, String tooLarge) throws IOException {
        long size;
        try (InputStream in = file.getInputStream()) {
            size = Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
        }
        if (size > maxBytes) {
            throw new FileTooLargeException(tooLarge);
        }
        return size;
    }
}
