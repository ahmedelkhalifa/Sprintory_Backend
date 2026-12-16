package team.sprintory_backend.attachment.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.SchemaProperty;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import team.sprintory_backend.attachment.dto.ImageFile;
import team.sprintory_backend.attachment.services.ImageService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.time.Duration;

/**
 * User avatars, project logos and workspace logos. Contract: docs/images-docs.md. Each picture
 * has one fixed URL built from an id; a GET answers the WebP or 404, and 304 when the browser's
 * {@code If-None-Match} matches the {@code ETag} (Spring checks that for a GET response that
 * carries one).
 */
@Tag(name = "Avatars and logos")
@RestController
@RequiredArgsConstructor
public class ImageController {

    static final String USER_AVATAR = "/api/v1/users/{userId}/avatar";
    static final String MY_AVATAR = "/api/v1/users/me/avatar";
    static final String PROJECT_LOGO = "/api/v1/projects/{projectId}/logo";
    static final String WORKSPACE_LOGO = "/api/v1/workspaces/{workspaceId}/logo";

    private final ImageService imageService;

    // --- avatars ---

    @Operation(summary = "Show a user's avatar (themself, and people sharing a workspace)")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "*/*",
            schema = @Schema(type = "string", format = "binary")))
    @GetMapping(USER_AVATAR)
    public ResponseEntity<Resource> avatar(@AuthenticationPrincipal AppUserDetails principal,
                                           @PathVariable Long userId) {
        return image(imageService.avatar(principal.getUser(), userId));
    }

    @Operation(summary = "Set my avatar: PNG, JPEG or WebP up to 5 MB", requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schemaProperties = @SchemaProperty(name = "file", schema = @Schema(type = "string", format = "binary")))))
    @PutMapping(MY_AVATAR)
    public ResponseEntity<Void> setAvatar(@AuthenticationPrincipal AppUserDetails principal,
                                          @Parameter(hidden = true) @RequestParam(name = "file", required = false)
                                          MultipartFile file) {
        imageService.setAvatar(principal.getUser(), file);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove my avatar")
    @DeleteMapping(MY_AVATAR)
    public ResponseEntity<Void> removeAvatar(@AuthenticationPrincipal AppUserDetails principal) {
        imageService.removeAvatar(principal.getUser());
        return ResponseEntity.noContent().build();
    }

    // --- project logos ---

    @Operation(summary = "Show a project's logo")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "*/*",
            schema = @Schema(type = "string", format = "binary")))
    @GetMapping(PROJECT_LOGO)
    public ResponseEntity<Resource> projectLogo(@AuthenticationPrincipal AppUserDetails principal,
                                                @PathVariable Long projectId) {
        return image(imageService.projectLogo(principal.getUser(), projectId));
    }

    @Operation(summary = "Set a project's logo (Project Manager, workspace admins)",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schemaProperties = @SchemaProperty(name = "file", schema = @Schema(type = "string", format = "binary")))))
    @PutMapping(PROJECT_LOGO)
    public ResponseEntity<Void> setProjectLogo(@AuthenticationPrincipal AppUserDetails principal,
                                               @PathVariable Long projectId,
                                               @Parameter(hidden = true) @RequestParam(name = "file", required = false)
                                               MultipartFile file) {
        imageService.setProjectLogo(principal.getUser(), projectId, file);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove a project's logo (Project Manager, workspace admins)")
    @DeleteMapping(PROJECT_LOGO)
    public ResponseEntity<Void> removeProjectLogo(@AuthenticationPrincipal AppUserDetails principal,
                                                  @PathVariable Long projectId) {
        imageService.removeProjectLogo(principal.getUser(), projectId);
        return ResponseEntity.noContent().build();
    }

    // --- workspace logos ---

    @Operation(summary = "Show a workspace's logo")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "*/*",
            schema = @Schema(type = "string", format = "binary")))
    @GetMapping(WORKSPACE_LOGO)
    public ResponseEntity<Resource> workspaceLogo(@AuthenticationPrincipal AppUserDetails principal,
                                                  @PathVariable Long workspaceId) {
        return image(imageService.workspaceLogo(principal.getUser(), workspaceId));
    }

    @Operation(summary = "Set a workspace's logo (workspace admins)", requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schemaProperties = @SchemaProperty(name = "file", schema = @Schema(type = "string", format = "binary")))))
    @PutMapping(WORKSPACE_LOGO)
    public ResponseEntity<Void> setWorkspaceLogo(@AuthenticationPrincipal AppUserDetails principal,
                                                 @PathVariable Long workspaceId,
                                                 @Parameter(hidden = true) @RequestParam(name = "file", required = false)
                                                 MultipartFile file) {
        imageService.setWorkspaceLogo(principal.getUser(), workspaceId, file);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove a workspace's logo (workspace admins)")
    @DeleteMapping(WORKSPACE_LOGO)
    public ResponseEntity<Void> removeWorkspaceLogo(@AuthenticationPrincipal AppUserDetails principal,
                                                    @PathVariable Long workspaceId) {
        imageService.removeWorkspaceLogo(principal.getUser(), workspaceId);
        return ResponseEntity.noContent().build();
    }

    /** Inline WebP with the attachments' safety headers, cached privately for 5 minutes. */
    private static ResponseEntity<Resource> image(ImageFile image) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("image/webp"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", AttachmentController.CONTENT_SECURITY_POLICY)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
                .eTag(image.key())
                .body(image.content());
    }
}
