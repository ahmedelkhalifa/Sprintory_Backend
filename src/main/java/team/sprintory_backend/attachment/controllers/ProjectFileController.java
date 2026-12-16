package team.sprintory_backend.attachment.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.SchemaProperty;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import team.sprintory_backend.attachment.dto.AttachProjectFileRequest;
import team.sprintory_backend.attachment.dto.AttachProjectFileResponse;
import team.sprintory_backend.attachment.dto.ProjectFileOrder;
import team.sprintory_backend.attachment.dto.ProjectFileResponse;
import team.sprintory_backend.attachment.dto.ProjectFileTask;
import team.sprintory_backend.attachment.dto.UpdateProjectFileRequest;
import team.sprintory_backend.attachment.services.AttachmentService;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.time.Duration;
import java.util.List;

/**
 * Files of the whole project, which tasks reuse without uploading them again. Contract:
 * docs/project-files-docs.md. The rules live in {@link AttachmentService}; the paths under
 * {@code /project-files/{fileId}} find the project through the file.
 */
@Tag(name = "Project files")
@RestController
@RequiredArgsConstructor
public class ProjectFileController {

    static final String PROJECT_FILES = "/api/v1/projects/{projectId}/files";
    static final String PROJECT_FILE = "/api/v1/project-files/{fileId}";

    private final AttachmentService attachmentService;

    @Operation(summary = "List the project's files, searched by name (order: newest, name or size)")
    @GetMapping(PROJECT_FILES)
    public PageResponse<ProjectFileResponse> list(@AuthenticationPrincipal AppUserDetails principal,
                                                  @PathVariable Long projectId,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(required = false) String order,
                                                  Pageable pageable) {
        return attachmentService.listProjectFiles(principal.getUser(), projectId, q,
                ProjectFileOrder.fromQuery(order), Pageables.withoutSort(pageable));
    }

    /** {@code multipart/form-data} with one part named {@code files} per file, as a task upload. */
    @Operation(summary = "Upload up to 5 files of 20 MB each (not Viewers)",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schemaProperties = @SchemaProperty(name = "files",
                            array = @ArraySchema(schema = @Schema(type = "string", format = "binary"))))))
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping(PROJECT_FILES)
    public ResponseEntity<List<ProjectFileResponse>> upload(@AuthenticationPrincipal AppUserDetails principal,
                                                            @PathVariable Long projectId,
                                                            @Parameter(hidden = true)
                                                            @RequestParam(name = "files", required = false)
                                                            List<MultipartFile> files) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(attachmentService.uploadProjectFiles(principal.getUser(), projectId, files));
    }

    @Operation(summary = "Rename or describe a file (its uploader, or the Project Manager)")
    @PatchMapping(PROJECT_FILE)
    public ProjectFileResponse update(@AuthenticationPrincipal AppUserDetails principal,
                                      @PathVariable Long fileId,
                                      @Valid @org.springframework.web.bind.annotation.RequestBody
                                      UpdateProjectFileRequest request) {
        return attachmentService.updateProjectFile(principal.getUser(), fileId, request);
    }

    @Operation(summary = "Delete a file from the project and every task (its uploader, or the Project Manager)")
    @DeleteMapping(PROJECT_FILE)
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long fileId) {
        attachmentService.deleteProjectFile(principal.getUser(), fileId);
        return ResponseEntity.noContent().build();
    }

    /** Always a download, never shown in the page; not cached. */
    @Operation(summary = "Download a file")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "*/*",
            schema = @Schema(type = "string", format = "binary")))
    @GetMapping(PROJECT_FILE)
    public ResponseEntity<Resource> download(@AuthenticationPrincipal AppUserDetails principal,
                                             @PathVariable Long fileId) {
        return AttachmentController.fileResponse(attachmentService.downloadProjectFile(principal.getUser(), fileId),
                ContentDisposition.attachment(), CacheControl.noStore());
    }

    /** Images only, shown inline for thumbnails; cached briefly by the viewer's browser only. */
    @Operation(summary = "Show an image file, for thumbnails")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "*/*",
            schema = @Schema(type = "string", format = "binary")))
    @GetMapping(PROJECT_FILE + "/preview")
    public ResponseEntity<Resource> preview(@AuthenticationPrincipal AppUserDetails principal,
                                            @PathVariable Long fileId) {
        return AttachmentController.fileResponse(attachmentService.previewProjectFile(principal.getUser(), fileId),
                ContentDisposition.inline(), CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate());
    }

    @Operation(summary = "List the tasks a file is attached to")
    @GetMapping(PROJECT_FILE + "/tasks")
    public List<ProjectFileTask> tasks(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long fileId) {
        return attachmentService.projectFileTasks(principal.getUser(), fileId);
    }

    @Operation(summary = "Attach a file to chosen tasks or to a sprint's tasks (not Viewers)")
    @PostMapping(PROJECT_FILE + "/tasks")
    public AttachProjectFileResponse attach(@AuthenticationPrincipal AppUserDetails principal,
                                            @PathVariable Long fileId,
                                            @Valid @org.springframework.web.bind.annotation.RequestBody
                                            AttachProjectFileRequest request) {
        return attachmentService.attachProjectFile(principal.getUser(), fileId, request);
    }

    @Operation(summary = "Detach a file from one task (not Viewers)")
    @DeleteMapping(PROJECT_FILE + "/tasks/{taskId}")
    public ResponseEntity<Void> detach(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long fileId, @PathVariable Long taskId) {
        attachmentService.detachProjectFile(principal.getUser(), fileId, taskId);
        return ResponseEntity.noContent().build();
    }
}
