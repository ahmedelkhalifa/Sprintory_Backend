package team.sprintory_backend.ai.models;

import java.util.Objects;

public record InsightSubject(SubjectType type, long id, String label) {
    public InsightSubject {
        Objects.requireNonNull(type);
        if (id <= 0 || label == null || label.isBlank()) throw new IllegalArgumentException("Invalid subject");
    }
}
