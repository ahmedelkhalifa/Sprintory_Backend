package team.sprintory_backend.attachment.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** Deliberately opt-in; run only with a dedicated test or not-yet-active empty AWS bucket. */
@EnabledIfSystemProperty(named = "sprintory.s3.awsSmoke", matches = "true")
class S3AttachmentStorageAwsSmokeTest {
    @TempDir Path dir;

    @Test void actualAwsUploadDownloadAndDelete() throws Exception {
        String bucket = System.getenv("SPRINTORY_S3_TEST_BUCKET");
        String region = System.getenv("AWS_REGION");
        assertNotNull(bucket, "Explicitly set SPRINTORY_S3_TEST_BUCKET");
        assertFalse(bucket.isBlank());
        assertNotNull(region, "Explicitly set AWS_REGION");
        assertFalse(region.isBlank());
        try (var s3 = new S3AttachmentConfiguration().attachmentS3Client(region)) {
            var storage = new S3AttachmentStorage(s3, bucket, dir.toString());
            // Refuse to test with already-migrated attachments; do not touch anyone else's objects.
            try (var files = storage.storedFiles()) {
                assertTrue(files.findAny().isEmpty(), "Use a fresh dedicated bucket before migration");
            }
            byte[] expected = "%PDF-1.7\nSprintory AWS smoke test".getBytes(StandardCharsets.UTF_8);
            Path temp = storage.createTempFile();
            Files.write(temp, expected);
            String key = storage.store(temp);
            try {
                assertArrayEquals(expected, storage.load(key).getContentAsByteArray());
            } finally {
                assertTrue(storage.delete(key), "Smoke object should be removed");
            }
            assertFalse(storage.delete(key));
            assertThrows(StoredFileMissingException.class, () -> storage.load(key));
        }
    }
}
