package team.sprintory_backend.ai.dto;

import java.time.LocalDate;
import java.util.List;

public record InsightListResponse(List<InsightResponse> insights, LocalDate today) {
    public InsightListResponse { insights = List.copyOf(insights); }
}
