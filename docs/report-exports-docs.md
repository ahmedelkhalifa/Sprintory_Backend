# Report exports

The export endpoints produce authenticated CSV/PDF for existing progress, sprint, time and workload reports, subject to the same membership, scope and filters as the read APIs. They do not persist a report file or create a public storage URL. The export logic generates a bounded result before returning bytes. Content-Disposition communicates the filename; callers must handle JSON errors instead of assuming every response is a file.

CSV output escapes delimiters and formula-like cells; PDF uses a bundled Unicode font, with an optional REPORT_EXPORT_FONT override. Font/runtime needs are part of the Docker and CI setup. EXPORT_TOO_LARGE and EXPORT_RATE_LIMIT are explicit refusals, not incomplete data. Inspect ReportExportService and export writers for size/rate bounds and format-specific behavior. Successful export is audited as REPORT_EXPORTED (V27).

Do not replace an authorized report query with raw table scans. The separate project-handover worker creates a ZIP of closure materials; it is not the synchronous report export feature.

## Implementation reference

- REST: [Reports](reference/api/reports.md).
- [report DTOs and enums](reference/dto/report.md).
- [ReportExportService](../src/main/java/team/sprintory_backend/report/export/ReportExportService.java).
- [ReportExportController](../src/main/java/team/sprintory_backend/report/controllers/ReportExportController.java).
- Related: [reports-docs](reports-docs.md), [project-lifecycle-docs](project-lifecycle-docs.md), [deployment](deployment.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
