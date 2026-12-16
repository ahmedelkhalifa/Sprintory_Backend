package team.sprintory_backend.schedule.exceptions;

import team.sprintory_backend.schedule.dto.ScheduleConflictDetail;

import java.util.List;

/**
 * New task dates would create schedule conflicts and the request did not confirm them
 * ({@code confirmScheduleConflict}): 409 SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED, nothing saved.
 */
public class ScheduleConflictConfirmationException extends RuntimeException {
    private final List<ScheduleConflictDetail> conflicts;

    public ScheduleConflictConfirmationException(List<ScheduleConflictDetail> conflicts) {
        super("These dates create a schedule conflict. Save anyway?");
        this.conflicts = List.copyOf(conflicts);
    }

    public List<ScheduleConflictDetail> conflicts() {
        return conflicts;
    }
}
