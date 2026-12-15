package team.sprintory_backend.report.services;

import team.sprintory_backend.common.dto.UserRef;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.report.dto.ReportTask;
import team.sprintory_backend.report.dto.SprintReportResponse;
import team.sprintory_backend.report.dto.SprintReportResponse.Amount;
import team.sprintory_backend.report.dto.SprintReportResponse.Header;
import team.sprintory_backend.report.dto.SprintReportResponse.Item;
import team.sprintory_backend.report.dto.SprintReportResponse.Percent;
import team.sprintory_backend.report.dto.SprintReportResponse.TaskLists;
import team.sprintory_backend.report.dto.SprintTaskRow;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintCommitment;
import team.sprintory_backend.sprint.models.SprintOutcome;
import team.sprintory_backend.sprint.models.SprintScopeChange;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Sprint report's rules (docs/reports-docs.md §5): plain functions over data the service has
 * loaded, so they are tested without Spring or a database.
 */
public final class SprintReportCalculator {

    private SprintReportCalculator() {
    }

    /**
     * @param commitments the start snapshot, in sprint order
     * @param changes     post-start scope changes, oldest first
     * @param outcomes    the end snapshot, in sprint order (empty while active)
     * @param live        the tasks now in the sprint (used only while active)
     * @param tasks       every task above as it is now, by id, deleted ones included
     */
    public static SprintReportResponse build(Sprint sprint, List<SprintCommitment> commitments,
                                             List<SprintScopeChange> changes, List<SprintOutcome> outcomes,
                                             List<SprintTaskRow> live, Map<Long, ReportTask> tasks,
                                             LocalDate today) {
        boolean ended = sprint.getStatus().isEnded();
        // A null value is an unestimated task, so these maps are read with containsKey.
        Map<Long, Integer> committedEstimate = new LinkedHashMap<>();
        Map<Long, String> keys = new HashMap<>();
        commitments.forEach(c -> {
            committedEstimate.put(c.getTaskId(), c.getCommittedEstimate());
            keys.put(c.getTaskId(), c.getTaskKey());
        });
        Map<Long, Integer> endEstimate = new HashMap<>();
        List<Long> completed = new ArrayList<>();
        List<Long> carriedOver = new ArrayList<>();
        for (SprintOutcome outcome : outcomes) {
            endEstimate.put(outcome.getTaskId(), outcome.getEstimate());
            keys.put(outcome.getTaskId(), outcome.getTaskKey());
            (outcome.getOutcome() == SprintOutcome.Result.DONE ? completed : carriedOver).add(outcome.getTaskId());
        }
        Map<Long, Integer> currentEstimate = new HashMap<>();
        tasks.values().forEach(task -> currentEstimate.put(task.taskId(), task.estimate()));

        // Each task's last change decides "removed"; a task taken out and put back is not removed.
        Set<Long> addedOrder = new LinkedHashSet<>();
        Map<Long, SprintScopeChange.Action> lastChange = new LinkedHashMap<>();
        for (SprintScopeChange change : changes) {
            keys.putIfAbsent(change.getTaskId(), change.getTaskKey());
            if (change.getAction() == SprintScopeChange.Action.ADDED) addedOrder.add(change.getTaskId());
            lastChange.remove(change.getTaskId());
            lastChange.put(change.getTaskId(), change.getAction());
        }
        List<Long> added = addedOrder.stream().filter(id -> !committedEstimate.containsKey(id)).toList();
        List<Long> removed = lastChange.entrySet().stream()
                .filter(entry -> entry.getValue() == SprintScopeChange.Action.REMOVED).map(Map.Entry::getKey).toList();

        // Saved at the end, else saved at the start, else as it is now...
        Map<Long, Integer> points = new HashMap<>(currentEstimate);
        points.putAll(committedEstimate);
        points.putAll(endEstimate);
        // ...except that an active sprint's own tasks are live.
        List<Long> notDone = new ArrayList<>();
        if (!ended) {
            for (SprintTaskRow row : live) {
                points.put(row.taskId(), row.estimate());
                (row.category() == BoardColumnCategory.DONE ? completed : notDone).add(row.taskId());
            }
        }

        // A Jira-imported sprint saved nothing at its start or end: "not recorded", never 0.
        boolean hasStart = !commitments.isEmpty() || sprint.getCommittedPoints() != null;
        boolean hasEnd = !outcomes.isEmpty() || sprint.getCompletedPoints() != null;
        // Always the start snapshot, whatever happened to the tasks since.
        Amount committedAmount = hasStart ? amount(List.copyOf(committedEstimate.keySet()), committedEstimate) : null;
        Amount completedAmount = ended && !hasEnd ? null : amount(completed, points);
        Amount carriedAmount = ended && hasEnd ? amount(carriedOver, points) : null;
        Percent percent = committedAmount == null || completedAmount == null ? null : new Percent(
                ProgressReportCalculator.percent(completedAmount.tasks(), committedAmount.tasks()),
                ProgressReportCalculator.percent(completedAmount.points(), committedAmount.points()));

        Set<Long> listed = new HashSet<>();
        List.of(completed, carriedOver, removed, added, notDone).forEach(listed::addAll);
        long unestimated = listed.stream().filter(id -> points.get(id) == null).count();

        TaskLists lists = new TaskLists(items(completed, points, tasks, keys),
                ended ? items(carriedOver, points, tasks, keys) : null, items(removed, points, tasks, keys),
                items(added, points, tasks, keys), ended ? null : items(notDone, points, tasks, keys));
        return new SprintReportResponse(header(sprint), !ended, today, committedAmount,
                amount(added, points), amount(removed, points), completedAmount, carriedAmount,
                ended ? null : amount(notDone, points), percent, unestimated, lists);
    }

    private static Amount amount(List<Long> ids, Map<Long, Integer> points) {
        long sum = 0;
        for (Long id : ids) {
            Integer value = points.get(id);
            if (value != null) sum += value;
        }
        return new Amount(ids.size(), sum);
    }

    private static List<Item> items(List<Long> ids, Map<Long, Integer> points, Map<Long, ReportTask> tasks,
                                    Map<Long, String> keys) {
        return ids.stream().map(id -> {
            ReportTask task = tasks.get(id);
            if (task == null) return new Item(id, keys.get(id), null, points.get(id), null, true);
            UserRef assignee = task.assigneeId() == null ? null : new UserRef(task.assigneeId(), task.assigneeName());
            return new Item(id, task.key(), task.title(), points.get(id), assignee, task.deleted(), task.assignees());
        }).toList();
    }

    private static Header header(Sprint sprint) {
        LocalDate endedOn = sprint.getCompletedAt() == null ? null
                : LocalDate.ofInstant(sprint.getCompletedAt(), ZoneOffset.UTC);
        return new Header(sprint.getId(), sprint.getProject().getId(), sprint.getName(), sprint.getStatus(),
                sprint.getStartDate(), sprint.getEndDate(), endedOn, sprint.getGoal(), sprint.getGoalAchieved(),
                sprint.getOutcomeNote(), sprint.getCancelReason());
    }
}
