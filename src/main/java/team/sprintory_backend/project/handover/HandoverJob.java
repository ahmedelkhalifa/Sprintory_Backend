package team.sprintory_backend.project.handover;

import java.time.Instant;
import java.util.UUID;

/** Internal persisted job. Storage key is deliberately not part of the public DTO. */
record HandoverJob(UUID id, Long projectId, Long closureId, Long requestedBy, String status,
                   Instant requestedAt, Instant startedAt, Instant readyAt, Instant expiresAt,
                   String storageKey, Long sizeBytes, String error) {
    boolean expired(Instant now) { return expiresAt != null && !expiresAt.isAfter(now); }
    HandoverResponse response(Instant now) {
        String visibleStatus = "READY".equals(status) && expired(now) ? "EXPIRED" : status;
        return new HandoverResponse(id, projectId, closureId, requestedBy, visibleStatus, requestedAt, readyAt,
                expiresAt, sizeBytes, error, "READY".equals(visibleStatus)
                    ? "/api/v1/projects/" + projectId + "/handover-exports/" + id + "/download" : null);
    }
}
