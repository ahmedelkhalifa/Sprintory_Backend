package team.sprintory_backend.allocation.services;

import team.sprintory_backend.allocation.dto.AllocationWarning;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The allocation arithmetic (docs/allocations-docs.md §4), as plain functions: callers load the
 * allocations and pass them in, nothing here reads the database. PMP-53 builds its workload
 * tables on the same sweep.
 *
 * <p>Sweep line: every allocation adds its percent on its start day and removes it on the day
 * after its end day (never, for an open end). Walking those changes in date order with a running
 * total gives the total of every day; between two changes it stays the same.
 */
public final class AllocationLoad {

    private AllocationLoad() {
    }

    /** One allocation's period and percent; {@code end} null = until further notice. */
    public record Span(LocalDate start, LocalDate end, int percent) {
    }

    /** The highest day of a period and its split; the line "60% + 50% = 110%" in the dialog. */
    public record Peak(LocalDate date, int thisProject, int otherProjects) {
        public int total() {
            return thisProject + otherProjects;
        }
    }

    /**
     * The first day in [{@code from}, {@code to}] with the highest total of both lists, with
     * each list's share on that day. {@code to} null = the period never ends.
     */
    public static Peak peak(List<Span> thisProject, List<Span> otherProjects, LocalDate from, LocalDate to) {
        Peak peak = null;
        for (Step step : steps(from, to, thisProject, otherProjects)) {
            Peak candidate = new Peak(step.day(), step.totals()[0], step.totals()[1]);
            if (peak == null || candidate.total() > peak.total()) {
                peak = candidate;
            }
        }
        return peak;
    }

    /**
     * Where the person's task allocations do not fit their project allocation in
     * [{@code from}, {@code to}]: the first day with task share but no project allocation, and
     * the day where the tasks exceed the project allocation most (the first one on a tie). At
     * most one warning of each kind; empty when everything fits.
     */
    public static List<AllocationWarning> taskFit(List<Span> projectSpans, List<Span> taskSpans,
                                                  LocalDate from, LocalDate to) {
        AllocationWarning uncovered = null;
        AllocationWarning exceeded = null;
        for (Step step : steps(from, to, projectSpans, taskSpans)) {
            int project = step.totals()[0];
            int tasks = step.totals()[1];
            if (tasks == 0) {
                continue;
            }
            if (project == 0) {
                if (uncovered == null) {
                    uncovered = new AllocationWarning(AllocationWarning.Code.NO_PROJECT_ALLOCATION,
                            step.day(), tasks, 0);
                }
            } else if (tasks > project
                    && (exceeded == null || tasks - project > exceeded.taskTotal() - exceeded.projectPercent())) {
                exceeded = new AllocationWarning(AllocationWarning.Code.EXCEEDS_PROJECT_ALLOCATION,
                        step.day(), tasks, project);
            }
        }
        List<AllocationWarning> warnings = new ArrayList<>();
        if (uncovered != null) {
            warnings.add(uncovered);
        }
        if (exceeded != null) {
            warnings.add(exceeded);
        }
        return warnings;
    }

    /** From {@code day} until the next step, list {@code i} totals {@code totals[i]}. */
    private record Step(LocalDate day, int[] totals) {
    }

    /**
     * The days in [{@code from}, {@code to}] on which a total can change, {@code from} always
     * first, each with every list's total from that day on.
     */
    @SafeVarargs
    private static List<Step> steps(LocalDate from, LocalDate to, List<Span>... lists) {
        TreeMap<LocalDate, int[]> changes = new TreeMap<>();
        changes.put(from, new int[lists.length]);
        for (int i = 0; i < lists.length; i++) {
            for (Span span : lists[i]) {
                changes.computeIfAbsent(span.start(), day -> new int[lists.length])[i] += span.percent();
                if (span.end() != null) {
                    changes.computeIfAbsent(span.end().plusDays(1), day -> new int[lists.length])[i] -= span.percent();
                }
            }
        }
        int[] running = new int[lists.length];
        List<Step> steps = new ArrayList<>();
        for (Map.Entry<LocalDate, int[]> change : changes.entrySet()) {
            LocalDate day = change.getKey();
            if (to != null && day.isAfter(to)) {
                break;
            }
            for (int i = 0; i < lists.length; i++) {
                running[i] += change.getValue()[i];
            }
            // Changes before the period only build up the running total for its first day.
            if (!day.isBefore(from)) {
                steps.add(new Step(day, running.clone()));
            }
        }
        return steps;
    }
}
