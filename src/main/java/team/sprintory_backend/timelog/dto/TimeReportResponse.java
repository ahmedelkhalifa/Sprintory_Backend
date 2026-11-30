package team.sprintory_backend.timelog.dto;

import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.common.dto.UserRef;
import java.time.LocalDate;
import java.util.List;

/** Aggregates cover the entire filtered set, independently of the entries page. */
public record TimeReportResponse(PageResponse<Entry> entries, long totalMinutes,
                                 List<UserTotal> byUser, List<TaskTotal> byTask, List<DayTotal> byDay,
                                 LocalDate from, LocalDate to, boolean canViewAll) {
    public record Entry(long id, long taskId, String taskKey, String taskTitle, UserRef user,
                        LocalDate workDate, int minutes, String note) { }
    public record UserTotal(UserRef user, long totalMinutes) { }
    public record TaskTotal(long taskId, String taskKey, String taskTitle, long totalMinutes) { }
    public record DayTotal(LocalDate workDate, long totalMinutes) { }
}
