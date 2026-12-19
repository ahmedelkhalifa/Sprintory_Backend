package team.sprintory_backend.ai.engine;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static team.sprintory_backend.ai.engine.RiskScoring.*;

/** Reconstruct observed residence backwards, clipping at the window, creation and restore.
 * Legacy status names are not stable identifiers: stop at a mismatch or ambiguous name. */
final class ColumnHistory {
    record Residence(long taskId, long columnId, Instant start, Instant end, boolean current) {
        double days() { return Duration.between(start, end).toSeconds() / 86400.0; }
    }

    static List<Residence> observed(RiskFacts f) {
        Instant cutoff = f.now().minus(Duration.ofDays(HISTORY_DAYS));
        var columns = f.columns().stream().collect(Collectors.groupingBy(RiskFacts.Column::name));
        var byId = f.columns().stream().collect(Collectors.toMap(RiskFacts.Column::id, c -> c));
        var moves = f.history().stream().collect(Collectors.groupingBy(RiskFacts.Transition::taskId));
        List<Residence> result = new ArrayList<>();
        for (var task : f.tasks()) {
            if (!task.topLevel() || task.created() == null) continue;
            RiskFacts.Column column = byId.get(task.columnId());
            if (column == null) continue;
            Instant lower = later(cutoff, task.created());
            Instant end = f.now();
            boolean current = true;
            var rows = new ArrayList<>(moves.getOrDefault(task.id(), List.of()));
            Collections.reverse(rows); // loader sorts by timestamp and history ID
            for (var move : rows) {
                if (move.at().isBefore(lower)) break;
                if (move.restored()) {
                    append(result, task.id(), column, move.at(), end, current);
                    column = null;
                    break;
                }
                if (!Objects.equals(column.name(), move.to())) {
                    column = null;
                    break;
                }
                append(result, task.id(), column, move.at(), end, current);
                var previous = columns.getOrDefault(move.from(), List.of());
                if (previous.size() != 1) {
                    column = null;
                    break;
                }
                column = previous.get(0);
                end = move.at();
                current = false;
            }
            if (column != null) append(result, task.id(), column, lower, end, current);
        }
        return result;
    }

    private static void append(List<Residence> out, long task, RiskFacts.Column column,
                               Instant from, Instant to, boolean current) {
        // A column edit may have changed its name, category or limit. Never infer earlier residence.
        if (column.changed() == null) return;
        from = later(from, column.changed());
        if (to.isAfter(from)) out.add(new Residence(task, column.id(), from, to, current));
    }

    private static Instant later(Instant a, Instant b) { return a.isAfter(b) ? a : b; }

    private ColumnHistory() {}
}
