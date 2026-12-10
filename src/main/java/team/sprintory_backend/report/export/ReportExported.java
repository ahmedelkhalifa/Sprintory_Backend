package team.sprintory_backend.report.export;

import team.sprintory_backend.user.models.User;
import java.util.Map;

/** Published only after a complete export was generated, never carries file contents. */
public record ReportExported(User actor, long projectId, String report, ExportFormat format, Map<String,String> filters) {}
