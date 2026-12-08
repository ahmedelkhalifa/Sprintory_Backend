package team.sprintory_backend.attachment.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.InputStream;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Private S3 objects; metadata, authorization and retention remain in Sprintory. */
@Component
@ConditionalOnProperty(name = "app.attachments.storage", havingValue = "s3")
public class S3AttachmentStorage implements AttachmentStorage {
    static final String PREFIX = "attachments/";
    private static final Pattern KEY = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private final S3Client s3;
    private final String bucket;
    private final AttachmentTempFiles tempFiles;

    public S3AttachmentStorage(S3Client attachmentS3Client,
                               @Value("${app.attachments.s3.bucket}") String bucket,
                               @Value("${app.attachments.dir:./data/attachments}") String dir) {
        if (bucket.isBlank()) throw new IllegalArgumentException("ATTACHMENTS_S3_BUCKET is required for S3 attachments");
        this.s3 = attachmentS3Client;
        this.bucket = bucket;
        this.tempFiles = new AttachmentTempFiles(Path.of(dir).toAbsolutePath().normalize());
    }

    @Override public Path createTempFile() { return tempFiles.create(); }
    @Override public void deleteTemp(Path file) { tempFiles.delete(file); }
    @Override public int deleteTempFilesOlderThan(Instant cutoff) { return tempFiles.deleteOlderThan(cutoff); }

    @Override
    public String store(Path tempFile) {
        String key = UUID.randomUUID().toString();
        try {
            // File-backed request body is repeatable for SDK retries, no heap-sized byte array.
            s3.putObject(PutObjectRequest.builder().bucket(bucket).key(objectKey(key))
                    .serverSideEncryption(ServerSideEncryption.AES256).ifNoneMatch("*").build(), RequestBody.fromFile(tempFile));
        } catch (SdkException e) {
            // If S3 accepted the PUT but the acknowledgement was lost, orphan cleanup recovers it.
            throw failure("put", e);
        }
        tempFiles.delete(tempFile);
        return key;
    }

    @Override
    public Resource load(String key) {
        String object = objectKey(key);
        HeadObjectResponse head = head(object);
        if (head == null) throw new StoredFileMissingException(key);
        // Open the network stream only when the response writer consumes it, not in the DB
        // transaction. Spring's resource writer closes the stream, including aborted downloads.
        return new AbstractResource() {
            @Override public String getDescription() { return "Stored attachment"; }
            @Override public boolean exists() { return true; }
            @Override public long contentLength() { return head.contentLength(); }
            @Override public InputStream getInputStream() {
                try {
                    return s3.getObject(GetObjectRequest.builder().bucket(bucket).key(object).build());
                } catch (S3Exception e) {
                    if (e.statusCode() == 404) throw new StoredFileMissingException(key);
                    throw failure("get", e);
                } catch (SdkException e) {
                    throw failure("get", e);
                }
            }
        };
    }

    @Override
    public boolean delete(String key) {
        String object = objectKey(key);
        // S3 DELETE itself returns success even for a missing object. Preserve interface semantics.
        if (head(object) == null) return false;
        try {
            s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(object).build());
            return true;
        } catch (SdkException e) {
            throw failure("delete", e);
        }
    }

    @Override
    public Stream<StoredFile> storedFiles() {
        List<StoredFile> result = new ArrayList<>();
        try {
            // Enumerate all pages, and only accept the exact UUID layout. A failed list never
            // returns a partial inventory to the cleanup job.
            for (S3Object object : s3.listObjectsV2Paginator(ListObjectsV2Request.builder()
                    .bucket(bucket).prefix(PREFIX).build()).contents()) {
                String name = object.key();
                String key = name.substring(name.lastIndexOf('/') + 1);
                if (KEY.matcher(key).matches() && name.equals(objectKey(key))) {
                    result.add(new StoredFile(key, object.lastModified()));
                }
            }
        } catch (SdkException e) {
            throw failure("list", e);
        }
        return result.stream();
    }

    private HeadObjectResponse head(String object) {
        try {
            return s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(object).build());
        } catch (S3Exception e) {
            if (e.statusCode() == 404) return null;
            throw failure("head", e); // 403, 429, 5xx are not missing objects.
        } catch (SdkException e) {
            throw failure("head", e);
        }
    }

    static String objectKey(String key) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Not an attachment storage key.");
        }
        return PREFIX + key.substring(0, 2) + "/" + key.substring(2, 4) + "/" + key;
    }

    private static IllegalStateException failure(String operation, SdkException e) {
        // Do not log SDK exception messages/headers, URLs or credentials. Existing API handler
        // sends a generic 500; retain only safe diagnostics for operators.
        String detail = e instanceof S3Exception s3Error ? "HTTP " + s3Error.statusCode()
                : e.getClass().getSimpleName();
        return new IllegalStateException("Attachment storage " + operation + " failed (" + detail + ")");
    }
}
