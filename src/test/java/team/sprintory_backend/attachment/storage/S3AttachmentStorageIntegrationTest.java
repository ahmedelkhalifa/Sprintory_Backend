package team.sprintory_backend.attachment.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.core.sync.RequestBody;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Optional real SDK HTTP round-trip against a disposable S3 emulator. No AWS credentials. */
@EnabledIfSystemProperty(named = "sprintory.s3.integration", matches = "true")
class S3AttachmentStorageIntegrationTest {
    @TempDir Path dir;

    @Test void roundTripAndInventoryAgainstDisposableBucket() throws Exception {
        try (GenericContainer<?> localstack = new GenericContainer<>(DockerImageName.parse("localstack/localstack:4.12.0"))
                .withEnv("SERVICES", "s3")
                .withExposedPorts(4566)
                .waitingFor(Wait.forHttp("/_localstack/health").forStatusCode(200))
                .withStartupTimeout(Duration.ofMinutes(2))) {
            localstack.start();
            String bucket = "sprintory-test-attachments";
            try (S3Client s3 = S3Client.builder()
                    .endpointOverride(URI.create("http://" + localstack.getHost() + ":" + localstack.getMappedPort(4566)))
                    .forcePathStyle(true)
                    .region(Region.US_EAST_1)
                    .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
                    .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(30)))
                    .build()) {
                s3.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
                S3AttachmentStorage storage = new S3AttachmentStorage(s3, bucket, dir.toString());
                byte[] contents = "%PDF-1.7\nSprintory test".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                Path file = storage.createTempFile();
                Files.write(file, contents);
                String key = storage.store(file);
                assertFalse(Files.exists(file));
                assertArrayEquals(contents, storage.load(key).getContentAsByteArray());
                var head = s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(S3AttachmentStorage.objectKey(key)).build());
                assertEquals(contents.length, head.contentLength().longValue());
                assertEquals(ServerSideEncryption.AES256, head.serverSideEncryption());
                s3.putObject(PutObjectRequest.builder().bucket(bucket).key("attachments/README.txt").build(), RequestBody.fromString("not an attachment"));
                try (var files = storage.storedFiles()) {
                    assertEquals(List.of(key), files.map(AttachmentStorage.StoredFile::key).toList());
                }
                assertTrue(storage.delete(key));
                assertFalse(storage.delete(key));
                assertThrows(StoredFileMissingException.class, () -> storage.load(key));
                assertEquals("not an attachment", s3.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key("attachments/README.txt").build()).asUtf8String());
            }
        }
    }
}
