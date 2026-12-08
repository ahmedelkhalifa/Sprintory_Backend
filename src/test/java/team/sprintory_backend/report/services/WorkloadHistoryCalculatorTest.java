package team.sprintory_backend.report.services;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.allocation.services.AllocationLoad.Span;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse.Highest;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse.Person;
import team.sprintory_backend.report.services.WorkloadHistoryCalculator.Range;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** docs/reports-docs.md §6. */
class WorkloadHistoryCalculatorTest {
    /** A Wednesday. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    private static LocalDate nov(int day) {
        return LocalDate.of(2026, 11, day);
    }

    @Test
    void countsOverallocatedWeeksAverageAndHighest() {
        // AC 25: 60 % here all along, 50 % elsewhere for two weeks.
        Person person = WorkloadHistoryCalculator.person(7L, "Damir", true,
                List.of(new Span(nov(2), null, 60)), List.of(new Span(nov(2), nov(15), 50)),
                new Range(nov(2), nov(22)));

        assertEquals(List.of(110, 110, 60), person.weeks().stream().map(week -> week.total()).toList());
        assertEquals(2, person.overallocatedWeeks());
        assertEquals(93, person.averageWeekly());
        assertEquals(new Highest(110, nov(2), nov(8), List.of(nov(2), nov(3), nov(4), nov(5), nov(6), nov(7), nov(8))),
                person.highest());
    }

    @Test
    void aClosedProjectCountsOnlyBeforeTheDayItClosed() {
        // AC 28: completed on 15 January, so it counts up to 14 January.
        Instant closed = LocalDate.of(2027, 1, 15).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant();
        Span open = new Span(LocalDate.of(2027, 1, 5), null, 60);

        assertEquals(new Span(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 14), 60),
                WorkloadHistoryCalculator.clip(open, ProjectLifecycleState.COMPLETED, closed));
        assertNull(WorkloadHistoryCalculator.clip(new Span(LocalDate.of(2027, 1, 15), null, 60),
                ProjectLifecycleState.ARCHIVED, closed));
        assertEquals(open, WorkloadHistoryCalculator.clip(open, ProjectLifecycleState.ACTIVE, null));
    }

    @Test
    void rangeDefaultsToTheEightWeeksBeforeThisOneAndCoversWholeWeeks() {
        assertEquals(new Range(LocalDate.of(2026, 10, 12), LocalDate.of(2026, 12, 6)),
                WorkloadHistoryCalculator.range(null, null, TODAY));
        assertEquals(new Range(nov(2), nov(15)), WorkloadHistoryCalculator.range(nov(4), nov(10), TODAY));
        assertEquals(LocalDate.of(2026, 12, 13),
                WorkloadHistoryCalculator.range(nov(30), TODAY, TODAY).to(), "the current week may be chosen");
    }

    @Test
    void rangeRefusesFutureWeeksAndMoreThan26Weeks() {
        assertEquals("Future weeks cannot be chosen.", assertThrows(BadRequestException.class,
                () -> WorkloadHistoryCalculator.range(nov(30), LocalDate.of(2026, 12, 14), TODAY)).getMessage());
        assertEquals("The range cannot exceed 26 weeks.", assertThrows(BadRequestException.class,
                () -> WorkloadHistoryCalculator.range(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 12, 6), TODAY))
                .getMessage());
        assertEquals("Provide both from and to, or neither.", assertThrows(BadRequestException.class,
                () -> WorkloadHistoryCalculator.range(nov(2), null, TODAY)).getMessage());
    }
}
