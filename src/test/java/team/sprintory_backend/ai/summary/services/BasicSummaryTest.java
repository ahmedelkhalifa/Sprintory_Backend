package team.sprintory_backend.ai.summary.services;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.Kind;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.KeyNumber;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BasicSummaryTest {
    @Test
    void includesOnlyPackFactsAndAdvisoryText() {
        var pack=new SummaryPack(Kind.PROJECT,null,LocalDate.of(2026,12,20),null,null,null,
                List.of(new KeyNumber("totalTasks","Total tasks",8,"TASKS")),List.of(),Set.of("risk"),
                List.of("The project has 8 tasks."),List.of("An overdue task (WARNING)."));
        String text=BasicSummary.render(pack);
        assertTrue(text.contains("8 tasks"));
        assertTrue(text.contains("An overdue task"));
        assertTrue(text.contains("advisory"));
    }

    @Test
    void refusesUnsafeOrUnusableModelOutput() {
        String facts="The report has 3 tasks.";
        assertFalse(SummaryModel.usable("<script>alert(1)</script>",facts));
        assertFalse(SummaryModel.usable("   ",facts));
        assertFalse(SummaryModel.usable("The report contains 99 tasks. ".repeat(20),facts));
        assertTrue(SummaryModel.usable("The report contains 3 tasks. ".repeat(20),facts));
    }

    @Test
    void acceptsADateInWordsButNoInventedNumber() {
        String facts="The sprint ends on 2027-01-05.";
        assertTrue(SummaryModel.usable("The sprint ends on January 5, 2027. ".repeat(10),facts));
        assertFalse(SummaryModel.usable("The sprint ends on January 6, 2027. ".repeat(10),facts));
    }
}
