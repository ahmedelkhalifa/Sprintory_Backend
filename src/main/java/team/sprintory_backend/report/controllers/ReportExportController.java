package team.sprintory_backend.report.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.report.export.ReportExporter.ExportFile;
import team.sprintory_backend.report.export.ReportExportService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ReportExportController {
    private final ReportExportService exports;

    @GetMapping("/projects/{projectId}/reports/{report}/export")
    public ResponseEntity<byte[]> project(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
            @PathVariable String report, @RequestParam(required = false) String format, @RequestParam Map<String,String> filters) {
        return response(exports.project(principal.getUser(), projectId, report, format, filters));
    }
    @GetMapping("/sprints/{sprintId}/report/export")
    public ResponseEntity<byte[]> sprint(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId,
            @RequestParam(required = false) String format, @RequestParam Map<String,String> filters) {
        return response(exports.sprint(principal.getUser(), sprintId, format, filters));
    }
    private static ResponseEntity<byte[]> response(ExportFile file) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.bytes().length).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.filename()).build().toString())
                .header("X-Content-Type-Options", "nosniff").body(file.bytes());
    }
}
