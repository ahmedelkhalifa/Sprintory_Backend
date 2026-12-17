package team.sprintory_backend.ai.models;

public record InsightFactor(String label, Object value, double weight, double contribution) {
    public InsightFactor {
        if (label == null || label.isBlank() || !(value instanceof String || value instanceof Boolean
                || value instanceof Number) || (value instanceof Number n && !Double.isFinite(n.doubleValue()))
                || !Double.isFinite(weight) || weight < 0 || !Double.isFinite(contribution)) {
            throw new IllegalArgumentException("Invalid factor");
        }
    }
}
