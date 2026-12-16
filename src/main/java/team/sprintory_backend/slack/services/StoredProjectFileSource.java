package team.sprintory_backend.slack.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.attachment.repositories.ProjectFileRepository;
import team.sprintory_backend.attachment.storage.AttachmentStorage;

import java.io.IOException;

/** Only live project files, through the same local/S3 storage used by project downloads. */
@Component
@RequiredArgsConstructor
public class StoredProjectFileSource implements SlackProjectFileSource {
    private final ProjectFileRepository files;
    private final AttachmentStorage storage;

    @Override
    public Source open(long projectId, long fileId) throws IOException {
        var metadata = files.findSlackSource(projectId, fileId).orElse(null);
        if (metadata == null) {
            return null;
        }
        // The metadata query has completed; no DB transaction is held during the transfer.
        try {
            return new Source(metadata.getFileName(), metadata.getSizeBytes(),
                storage.load(metadata.getStorageKey()).getInputStream());
        } catch (RuntimeException e) {
            // Do not leak storage keys or provider details to logs or delivery metadata.
            throw new IOException("Project file storage unavailable");
        }
    }

    @Override
    public boolean exists(long projectId, long fileId) {
        return files.findSlackSource(projectId, fileId).isPresent();
    }
}
