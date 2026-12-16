package team.sprintory_backend.report.dto;

/**
 * Sprint report (PMP-55): what a listed task looks like now, deleted or not. {@code estimate} is the
 * current one; the report uses it only where nothing was saved. {@code assigneeId} null = unassigned.
 */
public record ReportTask(Long taskId, String key, String title, Integer estimate, Long assigneeId,
                         String assigneeName, boolean deleted,
                         java.util.List<team.sprintory_backend.common.dto.UserRef> assignees) {
    public ReportTask(Long taskId, String key, String title, Integer estimate, Long assigneeId,
                      String assigneeName, boolean deleted) {
        this(taskId, key, title, estimate, assigneeId, assigneeName, deleted, assigneeId == null
                ? java.util.List.of() : java.util.List.of(new team.sprintory_backend.common.dto.UserRef(assigneeId, assigneeName)));
    }
}
