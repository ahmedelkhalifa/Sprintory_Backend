package team.sprintory_backend.report.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "Reports")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ReportExportController {
    private final ReportExportService exports;

    @Operation(summary = "Export a report of a project as PDF or CSV",
            description = "The response is a file. A CSV export with several tables is a ZIP file. The report decides which filters are allowed; any other filter is refused.")
    @Parameter(name = "from", in = ParameterIn.QUERY, description = "Progress, time and workload-history", schema = @Schema(type = "string", format = "date"))
    @Parameter(name = "to", in = ParameterIn.QUERY, description = "Progress, time and workload-history", schema = @Schema(type = "string", format = "date"))
    @Parameter(name = "sprintId", in = ParameterIn.QUERY, description = "Progress and time; required for burndown", schema = @Schema(type = "integer", format = "int64"))
    @Parameter(name = "milestoneId", in = ParameterIn.QUERY, description = "Progress and time", schema = @Schema(type = "integer", format = "int64"))
    @Parameter(name = "userId", in = ParameterIn.QUERY, description = "Time", schema = @Schema(type = "integer", format = "int64"))
    @Parameter(name = "taskId", in = ParameterIn.QUERY, description = "Time", schema = @Schema(type = "integer", format = "int64"))
    @Parameter(name = "q", in = ParameterIn.QUERY, description = "Time: search in the task")
    @Parameter(name = "groupBy", in = ParameterIn.QUERY, description = "Time", schema = @Schema(allowableValues = {"task", "day"}))
    @Parameter(name = "unit", in = ParameterIn.QUERY, description = "Burndown", schema = @Schema(allowableValues = {"points", "tasks"}))
    @Parameter(name = "days", in = ParameterIn.QUERY, description = "Burndown", schema = @Schema(allowableValues = {"working", "calendar"}))
    @Parameter(name = "limit", in = ParameterIn.QUERY, description = "Velocity: number of sprints, 1 to 20", schema = @Schema(type = "integer"))
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "*/*",
            schema = @Schema(type = "string", format = "binary")))
    @GetMapping("/projects/{projectId}/reports/{report}/export")
    public ResponseEntity<byte[]> project(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long projectId,
            @Parameter(schema = @Schema(allowableValues = {"progress", "burndown", "velocity", "time", "workload-history"})) @PathVariable String report,
            @Parameter(schema = @Schema(allowableValues = {"pdf", "csv"})) @RequestParam(required = false) String format,
            @Parameter(hidden = true) @RequestParam Map<String,String> filters) {
        return response(exports.project(principal.getUser(), projectId, report, format, filters));
    }
    @Operation(summary = "Export the report of a sprint as PDF or CSV",
            description = "The response is a file; the CSV export is a ZIP file.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "*/*",
            schema = @Schema(type = "string", format = "binary")))
    @GetMapping("/sprints/{sprintId}/report/export")
    public ResponseEntity<byte[]> sprint(@AuthenticationPrincipal AppUserDetails principal, @PathVariable Long sprintId,
            @Parameter(schema = @Schema(allowableValues = {"pdf", "csv"})) @RequestParam(required = false) String format,
            @Parameter(hidden = true) @RequestParam Map<String,String> filters) {
        return response(exports.sprint(principal.getUser(), sprintId, format, filters));
    }
    private static ResponseEntity<byte[]> response(ExportFile file) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.bytes().length).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.filename()).build().toString())
                .header("X-Content-Type-Options", "nosniff").body(file.bytes());
    }
}
