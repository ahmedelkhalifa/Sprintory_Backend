package team.sprintory_backend.ai.summary.dto;

import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.exceptionHandler.BadRequestException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class SummaryDtos {
    private SummaryDtos() {}
    public enum Kind {
        PROJECT, SPRINT, WEEKLY;
        public static Kind parse(String value) {
            try { return valueOf(value.toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ex) { throw new BadRequestException("Unknown summary kind."); }
        }
    }
    public enum Mode { AI, BASIC }
    public record KeyNumber(String key,String label,long value,String unit) {}
    public record Author(long id,String name) {}
    public record SummaryResponse(UUID id,long projectId,Kind kind,Long sprintId,String text,Mode mode,
                                  List<KeyNumber> keyNumbers,List<InsightSource> sources,Author generatedBy,
                                  Instant generatedAt,LocalDate reportDate,LocalDate periodFrom,LocalDate periodTo,
                                  Instant riskComparisonAt) {}
    public record LatestSummaryResponse(SummaryResponse summary) {}
}
