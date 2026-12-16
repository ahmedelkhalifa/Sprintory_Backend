package team.sprintory_backend.schedule.dto;

import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;
import team.sprintory_backend.common.dto.UserRef;

/** Lightweight row: deliberately excludes rich text and other task detail fields. */
public record ScheduleTask(Long id, String key, String title, LocalDate startDate, LocalDate dueDate,
                           BoardColumnCategory statusCategory, Long statusId, String statusName,
                           TaskType type, Long assigneeId, String assignee, Long sprintId, Long milestoneId,
                           List<UserRef> assignees) {
    public ScheduleTask(Long id, String key, String title, LocalDate startDate, LocalDate dueDate,
                        BoardColumnCategory statusCategory, Long statusId, String statusName,
                        TaskType type, Long assigneeId, String assignee, Long sprintId, Long milestoneId) {
        this(id, key, title, startDate, dueDate, statusCategory, statusId, statusName, type,
                assigneeId, assignee, sprintId, milestoneId,
                assigneeId == null ? List.of() : List.of(new UserRef(assigneeId, assignee)));
    }

    public ScheduleTask withAssignees(List<UserRef> people) {
        return new ScheduleTask(id, key, title, startDate, dueDate, statusCategory, statusId, statusName, type,
                people.isEmpty() ? null : people.get(0).id(),
                people.isEmpty() ? null : people.stream().map(UserRef::name).collect(java.util.stream.Collectors.joining(", ")),
                sprintId, milestoneId, List.copyOf(people));
    }
    public boolean scheduled() { return startDate != null && dueDate != null; }
}
