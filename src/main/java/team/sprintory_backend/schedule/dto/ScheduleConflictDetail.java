package team.sprintory_backend.schedule.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;

/**
 * A conflict new task dates would create (409 SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED,
 * docs/schedule-docs.md §5): the {@link ScheduleConflict} fields, plus both tasks of a DEPENDENCY
 * conflict or the milestone of a MILESTONE conflict, with the dates that clash.
 */
public record ScheduleConflictDetail(ScheduleConflictType type, List<Long> taskIds, Long dependencyId,
                                     Long milestoneId, String message,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) Blocker blocker,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) Blocked blocked,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) Milestone milestone) {

    public record Blocker(Long id, String key, String title, LocalDate dueDate) {}

    public record Blocked(Long id, String key, String title, LocalDate startDate) {}

    public record Milestone(Long id, String name, LocalDate targetDate) {}
}
