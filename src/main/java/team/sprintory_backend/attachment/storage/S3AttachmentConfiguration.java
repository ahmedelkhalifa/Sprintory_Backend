package team.sprintory_backend.attachment.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.attachments.storage", havingValue = "s3")
class S3AttachmentConfiguration {
    @Bean(destroyMethod = "close")
    S3Client attachmentS3Client(@Value("${app.attachments.s3.region}") String region) {
        if (region.isBlank()) throw new IllegalArgumentException("AWS_REGION is required for S3 attachments");
        // Default AWS credentials provider chain; no credentials in application properties.
        return S3Client.builder()
                .region(Region.of(region))
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(60))
                        .apiCallAttemptTimeout(Duration.ofSeconds(25)))
                .build();
    }
}
