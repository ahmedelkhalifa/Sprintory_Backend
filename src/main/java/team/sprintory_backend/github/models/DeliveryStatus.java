package team.sprintory_backend.github.models;

/** Where a stored webhook delivery stands (R28, docs/integrations-docs.md §4.2). */
public enum DeliveryStatus {
    /** Stored, waiting for the worker (also between failed attempts). */
    PENDING,
    /** Linked (or moved) what it concerned. */
    PROCESSED,
    /** Concerned no active connection, or only read-only projects. */
    IGNORED,
    /** Failed on every attempt; kept with its last error, never retried. */
    FAILED
}
