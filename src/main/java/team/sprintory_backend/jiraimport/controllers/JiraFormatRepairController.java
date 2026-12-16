package team.sprintory_backend.jiraimport.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import team.sprintory_backend.jiraimport.services.JiraFormatRepairService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import java.io.IOException;

@Tag(name = "Jira import")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/jira-format-repair")
@RequiredArgsConstructor
public class JiraFormatRepairController {
    private final JiraFormatRepairService repair;
    @Operation(summary = "Preview the repair of imported texts (Project Manager)")
    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public JiraFormatRepairService.Report preview(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @RequestParam("csv") MultipartFile csv) throws IOException {
        validateUpload(csv);
        return repair.preview(principal.getUser(), projectId, csv.getBytes());
    }
    @Operation(summary = "Run the repair of imported texts (Project Manager)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public JiraFormatRepairService.Report execute(@AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long projectId, @RequestParam("csv") MultipartFile csv,
            @RequestParam("planToken") String planToken, @RequestParam("confirmation") String confirmation) throws IOException {
        validateUpload(csv);
        return repair.execute(principal.getUser(), projectId, csv.getBytes(), planToken, confirmation);
    }
    private static void validateUpload(MultipartFile csv) {
        if (csv == null || csv.isEmpty() || csv.getSize() > 10_000_000) {
            throw new BadRequestException("A Jira CSV file (up to 10 MB) is required.");
        }
    }
}
