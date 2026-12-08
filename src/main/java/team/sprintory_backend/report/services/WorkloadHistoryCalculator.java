package team.sprintory_backend.report.services;

import team.sprintory_backend.allocation.dto.WorkloadResponse.Bucket;
import team.sprintory_backend.allocation.dto.WorkloadResponse.Level;
import team.sprintory_backend.allocation.services.AllocationLoad;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse.Highest;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse.Person;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;

/**
 * The Workload history report's rules (docs/reports-docs.md §6): plain functions, so they are
 * tested without Spring or a database. Days and weeks come from PMP-53's {@link AllocationLoad},
 * so a week here is exactly a week on the Workload page.
 */
public final class WorkloadHistoryCalculator {

    /** Default: the 8 complete weeks before the current one. */
    private static final int DEFAULT_WEEKS = 8;
    private static final int MAX_WEEKS = 26;

    private WorkloadHistoryCalculator() {
    }

    /** From a Monday to a Sunday, both inclusive. */
    public record Range(LocalDate from, LocalDate to) {
    }

    public static Range range(LocalDate from, LocalDate to, LocalDate today) {
        LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (from == null && to == null) {
            return new Range(thisMonday.minusWeeks(DEFAULT_WEEKS), thisMonday.minusDays(1));
        }
        if (from == null || to == null) throw new BadRequestException("Provide both from and to, or neither.");
        if (from.isAfter(to)) throw new BadRequestException("'from' must not be after 'to'.");
        from = from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        to = to.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        // The current week may be chosen; a later one may not (AC 27).
        if (to.isAfter(thisMonday.plusDays(6))) throw new BadRequestException("Future weeks cannot be chosen.");
        if ((ChronoUnit.DAYS.between(from, to) + 1) / 7 > MAX_WEEKS) {
            throw new BadRequestException("The range cannot exceed 26 weeks.");
        }
        return new Range(from, to);
    }

    /**
     * A project that is no longer {@code ACTIVE} counts only before the day it closed (AC 28);
     * null when the allocation starts on or after that day.
     */
    public static AllocationLoad.Span clip(AllocationLoad.Span span, ProjectLifecycleState state, Instant closedAt) {
        if (state == ProjectLifecycleState.ACTIVE || closedAt == null) return span;
        LocalDate lastDay = LocalDate.ofInstant(closedAt, ZoneId.systemDefault()).minusDays(1);
        if (span.start().isAfter(lastDay)) return null;
        LocalDate end = span.end() == null || span.end().isAfter(lastDay) ? lastDay : span.end();
        return new AllocationLoad.Span(span.start(), end, span.percent());
    }

    /** One person's row from their (already clipped) project allocations here and elsewhere. */
    public static Person person(Long userId, String name, boolean currentMember, List<AllocationLoad.Span> here,
                                List<AllocationLoad.Span> others, Range range) {
        List<Bucket> weeks = AllocationLoad.buckets(AllocationLoad.daily(here, others, range.from(), range.to()), true);
        int overallocated = (int) weeks.stream().filter(week -> week.level() == Level.OVERALLOCATED).count();
        int average = (int) Math.round(weeks.stream().mapToInt(Bucket::total).average().orElse(0));
        Bucket top = weeks.get(0);
        for (Bucket week : weeks) {
            if (week.total() > top.total()) top = week;
        }
        return new Person(userId, name, currentMember, weeks, overallocated, average,
                new Highest(top.total(), top.start(), top.end(), top.peakDates()));
    }

    /** Highest week first, then name ignoring case, then user id. */
    public static List<Person> sort(List<Person> people) {
        return people.stream().sorted(Comparator.comparingInt((Person p) -> p.highest().total()).reversed()
                .thenComparing(Person::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(Person::userId)).toList();
    }
}
