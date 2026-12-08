package team.sprintory_backend.report.dto;

import java.time.LocalDate;

/** How many tasks something happened to on one day (Progress report trend, PMP-55). */
public record DayCount(LocalDate day, long count) {
}
