package team.sprintory_backend.allocation.dto;

import java.time.LocalDate;
import java.util.List;

/** PMP-53: project-scoped workload; never includes other project identities. */
public record WorkloadResponse(AllocationScope scope, boolean canManage, LocalDate today,
                               String granularity, LocalDate from, LocalDate to,
                               List<Person> people, List<Warning> warnings) {
    public enum Level {
        NOT_ALLOCATED, NORMAL, NEAR_FULL, OVERALLOCATED;

        public static Level of(int total) {
            if (total > 100) return OVERALLOCATED;
            if (total > 80) return NEAR_FULL;
            return total == 0 ? NOT_ALLOCATED : NORMAL;
        }
    }

    public record Bucket(LocalDate start, LocalDate end, int thisProject, int otherProjects,
                         int total, Level level, List<LocalDate> peakDates) {}
    public record Person(Long userId, String name, long openTasks, List<Bucket> buckets) {}
    public record Warning(Long userId, LocalDate from, LocalDate to, int peak) {}
    public record PersonPeak(Long userId, String name, int total, Level level) {}
    public record OwnPeak(int total, Level level) {}
}
