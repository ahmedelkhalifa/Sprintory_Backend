package team.sprintory_backend.calendar.services;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The iCalendar output (docs/integrations-docs.md §6.3). */
class CalendarRendererTest {

    private static final Instant NOW = Instant.parse("2026-12-12T09:00:00Z");

    @Test
    void writesAllDayEventsWithTheDayAfterAsEndAndAStableUid() {
        String ics = CalendarRenderer.render("Sprintory: Mobile app", List.of(
                new CalendarRenderer.Event("task-42@sprintory", "[SPR-12] Login page",
                        LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14), "Mobile app · To Do",
                        "http://localhost:5173/workspaces/1/projects/2/tasks/42"),
                new CalendarRenderer.Event("sprint-7@sprintory", "Sprint 3",
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10), "Mobile app", null)), NOW);

        assertTrue(ics.contains("X-WR-CALNAME:Sprintory: Mobile app"), ics);
        assertTrue(ics.contains("SUMMARY:[SPR-12] Login page"), ics);
        assertTrue(ics.contains("UID:task-42@sprintory"), ics);
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20261214"), ics);
        assertTrue(ics.contains("DTEND;VALUE=DATE:20261215"), "a one-day event ends the next day");
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20261201"), ics);
        assertTrue(ics.contains("DTEND;VALUE=DATE:20261211"), "a sprint ends the day after its last day");
        assertTrue(ics.contains("DTSTAMP:20261212T090000Z"), ics);
        assertTrue(ics.contains("URL:http://localhost:5173/workspaces/1/projects/2/tasks/42"), ics);
    }

    @Test
    void aCalendarWithoutEventsIsStillAValidCalendar() {
        String ics = CalendarRenderer.render("Sprintory: Archived", List.of(), NOW);

        assertTrue(ics.startsWith("BEGIN:VCALENDAR"), ics);
        assertTrue(ics.contains("VERSION:2.0"), ics);
        assertTrue(ics.strip().endsWith("END:VCALENDAR"), ics);
        assertFalse(ics.contains("BEGIN:VEVENT"), ics);
    }
}
