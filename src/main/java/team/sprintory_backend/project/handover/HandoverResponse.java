package team.sprintory_backend.project.handover;

import java.time.Instant;
import java.util.UUID;

public record HandoverResponse(UUID id, Long projectId, Long closureSummaryId, Long requestedBy,
        String status, Instant requestedAt, Instant readyAt, Instant expiresAt, Long sizeBytes,
        String error, String downloadUrl) {}
