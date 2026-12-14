package team.sprintory_backend.project.handover;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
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
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.util.List;
import java.util.UUID;

@Tag(name = "Project lifecycle")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/handover-exports")
@RequiredArgsConstructor
public class HandoverController {
    private final HandoverService service;
    @Operation(summary = "Request a handover export (Project Manager, or a workspace admin who is in the project)")
    @ApiResponse(responseCode = "202", useReturnTypeSchema = true)
    @PostMapping public ResponseEntity<HandoverResponse> request(@AuthenticationPrincipal AppUserDetails principal,@PathVariable Long projectId) {
        return ResponseEntity.accepted().body(service.request(principal.getUser(),projectId));
    }
    @Operation(summary = "List the recent handover exports (Project Manager, or a workspace admin who is in the project)")
    @GetMapping public List<HandoverResponse> list(@AuthenticationPrincipal AppUserDetails principal,@PathVariable Long projectId) {
        return service.list(principal.getUser(),projectId);
    }
    @Operation(summary = "Check the status of a handover export (Project Manager, or a workspace admin who is in the project)")
    @GetMapping("/{jobId}") public HandoverResponse get(@AuthenticationPrincipal AppUserDetails principal,@PathVariable Long projectId,@PathVariable UUID jobId) {
        return service.get(principal.getUser(),projectId,jobId);
    }
    @Operation(summary = "Download a finished handover export as a ZIP file (Project Manager, or a workspace admin who is in the project)")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "*/*",
            schema = @Schema(type = "string", format = "binary")))
    @GetMapping("/{jobId}/download") public ResponseEntity<Resource> download(@AuthenticationPrincipal AppUserDetails principal,@PathVariable Long projectId,@PathVariable UUID jobId) {
        var file=service.download(principal.getUser(),projectId,jobId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/zip"))
                .contentLength(file.size()).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .header("X-Content-Type-Options","nosniff").body(file.resource());
    }
}
