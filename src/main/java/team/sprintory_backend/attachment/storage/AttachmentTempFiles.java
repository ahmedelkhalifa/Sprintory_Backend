package team.sprintory_backend.attachment.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.stream.Stream;

/** Local workspace shared by both storage providers; file inspection/compression needs a Path. */
final class AttachmentTempFiles {
    private static final Logger log = LoggerFactory.getLogger(AttachmentTempFiles.class);
    private final Path dir;

    AttachmentTempFiles(Path root) {
        dir = root.resolve(LocalAttachmentStorage.TEMP_DIR);
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the temporary attachment directory", e);
        }
    }

    Path create() {
        try {
            return Files.createTempFile(dir, "upload-", ".tmp");
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create a temporary upload file", e);
        }
    }

    void delete(Path file) {
        if (file == null) return;
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete temporary upload file: {}", e.getClass().getSimpleName());
        }
    }

    int deleteOlderThan(Instant cutoff) {
        int deleted = 0;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                if (Files.isRegularFile(file) && Files.getLastModifiedTime(file).toInstant().isBefore(cutoff)
                        && Files.deleteIfExists(file)) deleted++;
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot clean the temporary upload directory", e);
        }
        return deleted;
    }
}
