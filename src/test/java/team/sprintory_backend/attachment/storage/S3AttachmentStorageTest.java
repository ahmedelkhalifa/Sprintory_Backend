package team.sprintory_backend.attachment.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import team.sprintory_backend.attachment.repositories.TaskAttachmentRepository;
import team.sprintory_backend.attachment.services.AttachmentCleanupJob;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.paginators.ListObjectsV2Iterable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class S3AttachmentStorageTest {
    private static final String KEY = "3fa2b6c1-0d4e-4f7a-9b8c-1d2e3f4a5b6c";
    private static final String OBJECT = "attachments/3f/a2/" + KEY;
    private static final String BUCKET = "sprintory-test";
    private static final byte[] CONTENT = {1, 2, 3};
    @TempDir Path dir;
    S3Client s3;
    S3AttachmentStorage storage;

    @BeforeEach void setUp() {
        s3 = mock(S3Client.class);
        storage = new S3AttachmentStorage(s3, BUCKET, dir.toString());
    }

    @Test void putUsesUuidPrivateEncryptionAndRemovesTempOnSuccess() throws Exception {
        Path temp = storage.createTempFile();
        Files.write(temp, CONTENT);
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenAnswer(call -> {
            PutObjectRequest request = call.getArgument(0);
            RequestBody body = call.getArgument(1);
            assertEquals(BUCKET, request.bucket());
            assertEquals(ServerSideEncryption.AES256, request.serverSideEncryption());
            assertEquals("*", request.ifNoneMatch());
            assertNull(request.acl());
            try (InputStream in = body.contentStreamProvider().newStream()) {
                assertArrayEquals(CONTENT, in.readAllBytes());
            }
            return PutObjectResponse.builder().build();
        });
        String key = storage.store(temp);
        verify(s3).putObject(argThat((PutObjectRequest r) -> r.key().equals(S3AttachmentStorage.objectKey(key))), any(RequestBody.class));
        assertFalse(Files.exists(temp));
    }

    @Test void failedPutLeavesTempForServiceFinallyAndSanitizesError() throws Exception {
        Path temp = storage.createTempFile();
        Files.write(temp, CONTENT);
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(SdkClientException.create("credential-like private details"));
        var e = assertThrows(IllegalStateException.class, () -> storage.store(temp));
        assertFalse(e.getMessage().contains("private details"));
        assertNull(e.getCause());
        assertTrue(Files.exists(temp));
        storage.deleteTemp(temp);
        assertFalse(Files.exists(temp));
    }

    @Test void loadChecksExistenceAndStreamsOnlyOnDemand() throws Exception {
        when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder().contentLength(3L).build());
        Resource resource = storage.load(KEY);
        verify(s3).headObject(HeadObjectRequest.builder().bucket(BUCKET).key(OBJECT).build());
        verify(s3, never()).getObject(any(GetObjectRequest.class));
        assertEquals(3L, resource.contentLength());
        var source = spy(new ByteArrayInputStream(CONTENT));
        when(s3.getObject(any(GetObjectRequest.class))).thenReturn(new ResponseInputStream<>(GetObjectResponse.builder().build(), source));
        try (InputStream in = resource.getInputStream()) {
            assertArrayEquals(CONTENT, in.readAllBytes());
        }
        verify(source).close();
    }

    @Test void missingObjectIsNotAnAccessDeniedOrTransientFailure() {
        when(s3.headObject(any(HeadObjectRequest.class))).thenThrow(S3Exception.builder().statusCode(404).build());
        assertThrows(StoredFileMissingException.class, () -> storage.load(KEY));
        assertFalse(storage.delete(KEY));
        verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));
        for (int status : List.of(403, 429, 503)) {
            doThrow(S3Exception.builder().statusCode(status).build()).when(s3).headObject(any(HeadObjectRequest.class));
            assertThrows(IllegalStateException.class, () -> storage.load(KEY));
            assertThrows(IllegalStateException.class, () -> storage.delete(KEY));
        }
    }

    @Test void deleteUsesOnlyTheValidatedObjectKey() {
        when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder().build());
        assertTrue(storage.delete(KEY));
        verify(s3).deleteObject(DeleteObjectRequest.builder().bucket(BUCKET).key(OBJECT).build());
    }

    @Test void unsafeKeysNeverReachAws() {
        for (String key : new String[]{null, "../x", "", "attachments/" + KEY, KEY.toUpperCase(java.util.Locale.ROOT)}) {
            assertThrows(IllegalArgumentException.class, () -> storage.load(key));
            assertThrows(IllegalArgumentException.class, () -> storage.delete(key));
        }
        verifyNoInteractions(s3);
    }

    @Test void inventoryTraversesPagesAndIgnoresUnrelatedOrMisplacedObjects() {
        String other = "4fa2b6c1-0d4e-4f7a-9b8c-1d2e3f4a5b6c";
        Instant time = Instant.parse("2026-01-01T00:00:00Z");
        ListObjectsV2Request request = ListObjectsV2Request.builder().bucket(BUCKET).prefix("attachments/").build();
        when(s3.listObjectsV2Paginator(request)).thenReturn(new ListObjectsV2Iterable(s3, request));
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenAnswer(call -> {
            ListObjectsV2Request req = call.getArgument(0);
            if (req.continuationToken() == null) return ListObjectsV2Response.builder().isTruncated(true)
                    .nextContinuationToken("next").contents(object(OBJECT, time), object("attachments/xx/yy/" + KEY, time)).build();
            assertEquals("next", req.continuationToken());
            return ListObjectsV2Response.builder().isTruncated(false)
                    .contents(object(S3AttachmentStorage.objectKey(other), time), object("attachments/README.txt", time), object("unrelated/" + KEY, time)).build();
        });
        try (Stream<AttachmentStorage.StoredFile> files = storage.storedFiles()) {
            assertEquals(List.of(new AttachmentStorage.StoredFile(KEY, time), new AttachmentStorage.StoredFile(other, time)), files.toList());
        }
        verify(s3, times(2)).listObjectsV2(any(ListObjectsV2Request.class));
    }

    @Test void inventoryFailureDoesNotReturnPartialResults() {
        ListObjectsV2Request request = ListObjectsV2Request.builder().bucket(BUCKET).prefix("attachments/").build();
        when(s3.listObjectsV2Paginator(request)).thenReturn(new ListObjectsV2Iterable(s3, request));
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(ListObjectsV2Response.builder()
                .isTruncated(true).nextContinuationToken("next").contents(object(OBJECT, Instant.now())).build())
                .thenThrow(S3Exception.builder().statusCode(503).build());
        assertThrows(IllegalStateException.class, storage::storedFiles);
    }

    @Test void cleanupDeletesOnlyOldUnreferencedObjectsInOurLayout() {
        String referenced = "4fa2b6c1-0d4e-4f7a-9b8c-1d2e3f4a5b6c";
        String recent = "5fa2b6c1-0d4e-4f7a-9b8c-1d2e3f4a5b6c";
        Instant old = Instant.now().minus(java.time.Duration.ofDays(2));
        ListObjectsV2Request request = ListObjectsV2Request.builder().bucket(BUCKET).prefix("attachments/").build();
        when(s3.listObjectsV2Paginator(request)).thenReturn(new ListObjectsV2Iterable(s3, request));
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(ListObjectsV2Response.builder()
                .isTruncated(false).contents(object(OBJECT, old), object(S3AttachmentStorage.objectKey(referenced), old),
                        object(S3AttachmentStorage.objectKey(recent), Instant.now()), object("attachments/README.txt", old)).build());
        when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder().build());
        TaskAttachmentRepository repository = mock(TaskAttachmentRepository.class);
        when(repository.findAllStorageKeys()).thenReturn(List.of(referenced));
        assertEquals(new AttachmentCleanupJob.Result(0, 1, 0), new AttachmentCleanupJob(repository,
                mock(team.sprintory_backend.attachment.repositories.ProjectFileRepository.class), storage, 30).run());
        verify(s3, times(1)).deleteObject(any(DeleteObjectRequest.class));
        verify(s3).deleteObject(DeleteObjectRequest.builder().bucket(BUCKET).key(OBJECT).build());
    }

    @Test void localTempCleanupNeverCallsS3() throws Exception {
        Path old = storage.createTempFile();
        Path recent = storage.createTempFile();
        Files.setLastModifiedTime(old, java.nio.file.attribute.FileTime.from(Instant.EPOCH));
        assertEquals(1, storage.deleteTempFilesOlderThan(Instant.now().minusSeconds(60)));
        assertFalse(Files.exists(old));
        assertTrue(Files.exists(recent));
        verifyNoInteractions(s3);
    }

    private static S3Object object(String key, Instant time) {
        return S3Object.builder().key(key).lastModified(time).build();
    }
}
