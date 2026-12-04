package team.sprintory_backend.allocation.services;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.allocation.dto.AllocationWarning;
import team.sprintory_backend.allocation.services.AllocationLoad.Peak;
import team.sprintory_backend.allocation.services.AllocationLoad.Span;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static team.sprintory_backend.allocation.dto.AllocationWarning.Code.EXCEEDS_PROJECT_ALLOCATION;
import static team.sprintory_backend.allocation.dto.AllocationWarning.Code.NO_PROJECT_ALLOCATION;

/** The arithmetic of docs/allocations-docs.md §4, without Spring or a database. */
class AllocationLoadTest {

    private static LocalDate jan(int day) {
        return LocalDate.of(2027, 1, day);
    }

    private static Span span(LocalDate start, LocalDate end, int percent) {
        return new Span(start, end, percent);
    }

    // --- peak ---

    @Test
    void overlappingAllocationsPeakWhereTheyOverlap() {
        // The story's example: 50% from 1 to 10 January and 60% from 5 to 20 January.
        Peak peak = AllocationLoad.peak(List.of(span(jan(5), jan(20), 60)), List.of(span(jan(1), jan(10), 50)),
                jan(1), jan(31));

        assertEquals(new Peak(jan(5), 60, 50), peak);
        assertEquals(110, peak.total());
    }

    @Test
    void touchingPeriodsDoNotAddUp() {
        Peak peak = AllocationLoad.peak(List.of(span(jan(1), jan(10), 50)), List.of(span(jan(11), jan(20), 50)),
                jan(1), jan(31));

        assertEquals(new Peak(jan(1), 50, 0), peak);
    }

    @Test
    void anOpenEndCountsOnEveryLaterDay() {
        LocalDate march = LocalDate.of(2027, 3, 1);
        Peak peak = AllocationLoad.peak(List.of(span(march, null, 40)), List.of(span(jan(1), null, 30)),
                jan(1), null);

        assertEquals(new Peak(march, 40, 30), peak);
    }

    @Test
    void aSingleAllocationIsItsOwnPeak() {
        Peak peak = AllocationLoad.peak(List.of(span(jan(5), jan(30), 60)), List.of(), jan(5), jan(30));

        assertEquals(new Peak(jan(5), 60, 0), peak);
    }

    @Test
    void anotherProjectCoveringPartOfThePeriodCountsOnlyWhereItOverlaps() {
        // Criterion 10: the peak, not the sum over the period. The other allocation started before it.
        Peak peak = AllocationLoad.peak(List.of(span(jan(1), jan(31), 60)),
                List.of(span(jan(19), LocalDate.of(2027, 2, 13), 50), span(LocalDate.of(2026, 12, 1), jan(3), 20)),
                jan(1), jan(31));

        assertEquals(new Peak(jan(19), 60, 50), peak);
    }

    // --- task shares ---

    @Test
    void taskAllocationsAboveTheProjectAllocationWarnOnTheWorstDay() {
        // Criterion 14: 40% on the project, task allocations adding up to 50%.
        List<AllocationWarning> warnings = AllocationLoad.taskFit(List.of(span(jan(1), jan(31), 40)),
                List.of(span(jan(1), jan(31), 25), span(jan(10), jan(20), 25)), jan(1), jan(31));

        assertEquals(List.of(new AllocationWarning(EXCEEDS_PROJECT_ALLOCATION, jan(10), 50, 40)), warnings);
    }

    @Test
    void taskAllocationsWithoutAProjectAllocationWarnOnTheFirstUncoveredDay() {
        // Criterion 15: the project allocation ends on the 10th, the task runs to the 20th.
        List<AllocationWarning> warnings = AllocationLoad.taskFit(List.of(span(jan(1), jan(10), 40)),
                List.of(span(jan(5), jan(20), 25)), jan(5), jan(20));

        assertEquals(List.of(new AllocationWarning(NO_PROJECT_ALLOCATION, jan(11), 25, 0)), warnings);
    }

    @Test
    void taskAllocationsInsideTheProjectAllocationGiveNoWarning() {
        List<AllocationWarning> warnings = AllocationLoad.taskFit(List.of(span(jan(1), null, 40)),
                List.of(span(jan(1), jan(31), 20), span(jan(1), jan(31), 20)), jan(1), null);

        assertTrue(warnings.isEmpty());
    }
}
