package team.sprintory_backend.timelog.dto;

import java.time.LocalDate;

public record TimeReportFilter(Long userId, Long taskId, Long sprintId, Long milestoneId,
                               String q, LocalDate from, LocalDate to, int page, int size) { }
