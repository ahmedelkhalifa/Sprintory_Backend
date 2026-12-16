package team.sprintory_backend.attachment.dto;

import org.springframework.core.io.Resource;

/** An avatar or logo to send: always WebP; its storage key is the {@code ETag} (docs/images-docs.md §3). */
public record ImageFile(String key, Resource content) {
}
