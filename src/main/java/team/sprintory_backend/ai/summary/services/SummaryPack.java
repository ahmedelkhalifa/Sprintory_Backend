package team.sprintory_backend.ai.summary.services;

import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.*;
import java.time.*;
import java.util.*;

/** Only shared, bounded facts; the model sees the same facts as the template, never report DTOs or chat. */
public record SummaryPack(Kind kind,Long sprintId,LocalDate reportDate,LocalDate from,LocalDate to,
                          Instant comparisonAt, List<KeyNumber> keyNumbers,List<InsightSource> sources,
                          Set<String> riskKeys,List<String> facts,List<String> mainRisks) {
    public SummaryPack {
        keyNumbers=List.copyOf(keyNumbers);
        sources=List.copyOf(sources);
        riskKeys=Set.copyOf(riskKeys);
        facts=List.copyOf(facts);
        mainRisks=List.copyOf(mainRisks);
    }
}
