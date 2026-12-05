package team.sprintory_backend.allocation.services;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.allocation.dto.WorkloadResponse;
import team.sprintory_backend.allocation.services.AllocationLoad.Span;
import team.sprintory_backend.allocation.services.AllocationLoad.Peak;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static team.sprintory_backend.allocation.dto.WorkloadResponse.Level.*;

class WorkloadCalculationTest {
    private static LocalDate jan(int day) { return LocalDate.of(2027, 1, day); }

    @Test
    void dailyExampleAndMergedWarning() {
        var days = AllocationLoad.daily(List.of(new Span(jan(5), jan(30), 60)),
                List.of(new Span(jan(19), LocalDate.of(2027, 2, 13), 50)), jan(5), LocalDate.of(2027, 2, 13));
        assertEquals(60, days.get(5).total());
        assertEquals(110, days.get(17).total());
        assertEquals(50, days.stream().filter(d -> d.date().equals(LocalDate.of(2027, 2, 5))).findFirst().orElseThrow().total());
        assertEquals(List.of(new WorkloadResponse.Warning(7L, jan(19), jan(30), 110)), AllocationLoad.warnings(7L, days));
        assertEquals(days.size(), AllocationLoad.buckets(days, false).size());
    }

    @Test
    void weeklyPeakAndAllPeakDates() {
        var days = AllocationLoad.daily(List.of(new Span(jan(18), null, 60)),
                List.of(new Span(jan(21), jan(24), 50)), jan(18), jan(24));
        var bucket = AllocationLoad.buckets(days, true).get(0);
        assertEquals(new WorkloadResponse.Bucket(jan(18), jan(24), 60, 50, 110, OVERALLOCATED,
                List.of(jan(21), jan(22), jan(23), jan(24))), bucket);
    }

    @Test
    void tiesUseFirstDaysSplitAndBoundaryWeeksAreClipped() {
        var days = AllocationLoad.daily(List.of(new Span(jan(22), jan(22), 90), new Span(jan(23), null, 40)),
                List.of(new Span(jan(23), null, 50)), jan(22), jan(26));
        var buckets = AllocationLoad.buckets(days, true);
        assertEquals(2, buckets.size());
        assertEquals(new WorkloadResponse.Bucket(jan(22), jan(24), 90, 0, 90, NEAR_FULL,
                List.of(jan(22), jan(23), jan(24))), buckets.get(0));
        assertEquals(jan(25), buckets.get(1).start());
        assertEquals(jan(26), buckets.get(1).end());
    }

    @Test
    void zeroAndThresholds() {
        var bucket = AllocationLoad.buckets(AllocationLoad.daily(List.of(), List.of(), jan(1), jan(1)), false).get(0);
        assertEquals(NOT_ALLOCATED, bucket.level());
        assertEquals(NORMAL, WorkloadResponse.Level.of(1));
        assertEquals(NORMAL, WorkloadResponse.Level.of(80));
        assertEquals(NEAR_FULL, WorkloadResponse.Level.of(81));
        assertEquals(NEAR_FULL, WorkloadResponse.Level.of(100));
        assertEquals(OVERALLOCATED, WorkloadResponse.Level.of(101));
    }

    @Test
    void warningsMergeAcrossWeeksButNotAcrossANormalDay() {
        var days = AllocationLoad.daily(List.of(new Span(jan(1), null, 80)),
                List.of(new Span(jan(2), jan(4), 30), new Span(jan(5), jan(8), 50), new Span(jan(10), null, 30)), jan(1), jan(12));
        assertEquals(List.of(new WorkloadResponse.Warning(1L, jan(2), jan(8), 130),
                new WorkloadResponse.Warning(1L, jan(10), jan(12), 110)), AllocationLoad.warnings(1L, days));
    }

    @Test
    void sweepMatchesBruteForceOnRandomSpans() {
        Random random = new Random(53);
        LocalDate start = jan(1);
        for (int iteration = 0; iteration < 500; iteration++) {
            List<Span> here = randomSpans(random, start), other = randomSpans(random, start);
            List<Peak> days = AllocationLoad.daily(here, other, start, start.plusDays(61));
            for (Peak day : days) {
                assertEquals(brute(here, day.date()), day.thisProject());
                assertEquals(brute(other, day.date()), day.otherProjects());
            }
        }
    }

    private static List<Span> randomSpans(Random random, LocalDate start) {
        List<Span> result = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            LocalDate from = start.plusDays(random.nextInt(90) - 20);
            result.add(new Span(from, random.nextInt(5) == 0 ? null : from.plusDays(random.nextInt(30)),
                    1 + random.nextInt(100)));
        }
        return result;
    }

    private static int brute(List<Span> spans, LocalDate day) {
        return spans.stream().filter(s -> !day.isBefore(s.start()) && (s.end() == null || !day.isAfter(s.end())))
                .mapToInt(Span::percent).sum();
    }
}
