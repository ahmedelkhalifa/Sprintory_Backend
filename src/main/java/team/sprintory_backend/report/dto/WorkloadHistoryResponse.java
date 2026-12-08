package team.sprintory_backend.report.dto;

import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.dto.WorkloadResponse.Bucket;

import java.time.LocalDate;
import java.util.List;

/**
 * The Workload history report (PMP-55, docs/reports-docs.md §6). {@code from} is a Monday and
 * {@code to} a Sunday; {@code overallocatedPeople} is null for scope {@code OWN}.
 */
public record WorkloadHistoryResponse(AllocationScope scope, LocalDate today, LocalDate from, LocalDate to,
                                      Integer overallocatedPeople, List<Person> people) {

    /** {@code weeks} are the Workload page's weekly buckets, oldest first. */
    public record Person(Long userId, String name, boolean currentMember, List<Bucket> weeks,
                         int overallocatedWeeks, int averageWeekly, Highest highest) {
    }

    /** The week with the highest {@code total}, the earliest on a tie. */
    public record Highest(int total, LocalDate start, LocalDate end, List<LocalDate> peakDates) {
    }
}
