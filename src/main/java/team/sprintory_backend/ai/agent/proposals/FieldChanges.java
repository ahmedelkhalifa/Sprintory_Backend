package team.sprintory_backend.ai.agent.proposals;

import team.sprintory_backend.ai.agent.dto.ProposalResponse.Change;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Collects one item's changes for the card and its current values for the check on apply. */
final class FieldChanges {

    private final List<Change> changes = new ArrayList<>();
    private final Map<String, String> current = new LinkedHashMap<>();

    /** A value that is shown as it is stored. */
    void add(String field, Object before, Object after) {
        add(field, before, after, text(before), text(after));
    }

    /**
     * A value shown differently than it is stored, such as a name for an id. A value that stays the same is
     * not shown, but it is still compared on apply: the request would otherwise undo someone's newer edit.
     */
    void add(String field, Object before, Object after, String shownBefore, String shownAfter) {
        current.put(field, text(before));
        if (!Objects.equals(text(before), text(after))) {
            changes.add(new Change(field, shownBefore, shownAfter));
        }
    }

    List<Change> changes() {
        return changes;
    }

    Map<String, String> current() {
        return current;
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }
}
