package team.sprintory_backend.notification.events;

import team.sprintory_backend.allocation.models.Allocation;
import team.sprintory_backend.user.models.User;

/**
 * An allocation was added, really changed or deleted by someone (PMP-52). For {@code CHANGED} and
 * {@code REMOVED} the allocation holds its new values or the deleted ones. Allocations ended or
 * deleted because the person left the project publish nothing.
 */
public record AllocationChanged(Kind kind, Allocation allocation, User actor) {

    public enum Kind {
        ADDED, CHANGED, REMOVED
    }
}
