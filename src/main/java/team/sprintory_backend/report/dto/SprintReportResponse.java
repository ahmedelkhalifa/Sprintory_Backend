package team.sprintory_backend.report.dto;

import team.sprintory_backend.common.dto.UserRef;
import team.sprintory_backend.sprint.models.SprintGoalAchieved;
import team.sprintory_backend.sprint.models.SprintStatus;

import java.time.LocalDate;
import java.util.List;

/**
 * The Sprint report (PMP-55, docs/reports-docs.md §5). An ended sprint's numbers are frozen; an
 * active one's are live ({@code live}). A null amount means "not recorded" (shown as "–"), never 0.
 */
public record SprintReportResponse(Header sprint, boolean live, LocalDate today,
                                   Amount committed, Amount added, Amount removed, Amount completed,
                                   Amount carriedOver, Amount notDone, Percent completionPercent,
                                   long unestimatedTasks, TaskLists tasks) {

    /** {@code endedOn} is the UTC day it was closed or cancelled, as on the burndown. */
    public record Header(Long id, Long projectId, String name, SprintStatus status, LocalDate startDate,
                         LocalDate endDate, LocalDate endedOn, String goal, SprintGoalAchieved goalAchieved,
                         String goalNote, String cancelReason) {
    }

    /** Unestimated tasks count 0 points. */
    public record Amount(long tasks, long points) {
    }

    /** Completed / committed, rounded half up; each null when nothing was committed. */
    public record Percent(Integer tasks, Integer points) {
    }

    /** {@code carriedOver} is null for an active sprint, {@code notDone} for an ended one. */
    public record TaskLists(List<Item> completed, List<Item> carriedOver, List<Item> removed,
                            List<Item> addedAfterStart, List<Item> notDone) {
    }

    /** {@code points} are the ones used in the numbers; title and assignee are current. */
    public record Item(Long taskId, String key, String title, Integer points, UserRef assignee, boolean deleted,
                       List<UserRef> assignees) {
        public Item(Long taskId, String key, String title, Integer points, UserRef assignee, boolean deleted) {
            this(taskId, key, title, points, assignee, deleted, assignee == null ? List.of() : List.of(assignee));
        }
    }
}
