package team.sprintory_backend.project.handover;

import java.util.List;
import team.sprintory_backend.project.dto.ProjectClosureSummary;
import tools.jackson.databind.JsonNode;

record HandoverSnapshot(ProjectClosureSummary.Saved closure, List<JsonNode> tasks, List<JsonNode> comments,
                        List<JsonNode> history, List<Attachment> attachments) {
    record Attachment(long id, long taskId, String taskKey, String fileName, String type,
                      long sizeBytes, String storageKey, String zipPath) {}
}
