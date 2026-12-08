package team.sprintory_backend.attachment.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.services.s3.S3Client;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AttachmentStorageConfigurationTest {
    @TempDir Path dir;

    private ApplicationContextRunner context() {
        return new ApplicationContextRunner()
                .withUserConfiguration(LocalAttachmentStorage.class, S3AttachmentStorage.class, S3AttachmentConfiguration.class)
                .withPropertyValues("app.attachments.dir=" + dir);
    }

    @Test void localIsDefaultAndDoesNotConstructAwsClient() {
        context().run(ctx -> {
            assertInstanceOf(LocalAttachmentStorage.class, ctx.getBean(AttachmentStorage.class));
            assertEquals(0, ctx.getBeansOfType(S3Client.class).size());
        });
    }

    @Test void s3UsesOneProviderAndRequiresRegionAndBucket() {
        context().withPropertyValues("app.attachments.storage=s3", "app.attachments.s3.region=eu-central-1",
                "app.attachments.s3.bucket=sprintory-test").run(ctx -> {
            assertInstanceOf(S3AttachmentStorage.class, ctx.getBean(AttachmentStorage.class));
            assertEquals(1, ctx.getBeansOfType(S3Client.class).size());
        });
        context().withPropertyValues("app.attachments.storage=s3", "app.attachments.s3.region=",
                "app.attachments.s3.bucket=sprintory-test").run(ctx -> assertNotNull(ctx.getStartupFailure()));
        context().withPropertyValues("app.attachments.storage=s3", "app.attachments.s3.region=eu-central-1",
                "app.attachments.s3.bucket=").run(ctx -> assertNotNull(ctx.getStartupFailure()));
    }

    @Test void invalidProviderCannotSilentlySelectLocal() {
        context().withPropertyValues("app.attachments.storage=typo").run(ctx ->
                assertEquals(0, ctx.getBeansOfType(AttachmentStorage.class).size()));
    }
}
