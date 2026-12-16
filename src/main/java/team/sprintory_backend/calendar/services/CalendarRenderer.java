package team.sprintory_backend.calendar.services;

import net.fortuna.ical4j.data.CalendarOutputter;
import net.fortuna.ical4j.model.Calendar;
import net.fortuna.ical4j.model.component.VEvent;
import net.fortuna.ical4j.model.property.Description;
import net.fortuna.ical4j.model.property.DtStamp;
import net.fortuna.ical4j.model.property.ProdId;
import net.fortuna.ical4j.model.property.Uid;
import net.fortuna.ical4j.model.property.Url;
import net.fortuna.ical4j.model.property.XProperty;
import net.fortuna.ical4j.model.property.immutable.ImmutableCalScale;
import net.fortuna.ical4j.model.property.immutable.ImmutableVersion;
import net.fortuna.ical4j.validate.ValidationException;

import java.io.IOException;
import java.io.StringWriter;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Turns feed events into an iCalendar (RFC 5545) document (docs/integrations-docs.md §4.3.3). Pure:
 * no repositories, and "now" (the DTSTAMP) is passed in. Every event is all-day, so it never
 * shifts with time zones; as the format requires, DTEND is the day after the last day.
 */
public final class CalendarRenderer {

    /** One all-day event, {@code firstDay} to {@code lastDay} inclusive. {@code url} may be null. */
    public record Event(String uid, String title, LocalDate firstDay, LocalDate lastDay,
                        String description, String url) {
    }

    private CalendarRenderer() {
    }

    public static String render(String calendarName, List<Event> events, Instant now) {
        Calendar calendar = new Calendar();
        calendar.add(new ProdId("-//Sprintory//Calendar feed//EN"));
        calendar.add(ImmutableVersion.VERSION_2_0);
        calendar.add(ImmutableCalScale.GREGORIAN);
        // Google and Apple show this name for a subscribed calendar.
        calendar.add(new XProperty("X-WR-CALNAME", calendarName));
        for (Event item : events) {
            LocalDate lastDay = item.lastDay().isBefore(item.firstDay()) ? item.firstDay() : item.lastDay();
            VEvent event = new VEvent(item.firstDay(), lastDay.plusDays(1), item.title());
            event.replace(new DtStamp(now));
            event.add(new Uid(item.uid()));
            event.add(new Description(item.description()));
            if (item.url() != null) {
                event.add(new Url(URI.create(item.url())));
            }
            calendar.add(event);
        }
        StringWriter out = new StringWriter();
        try {
            // No validation: a calendar with no events is valid for us (a read-only project, §6.2).
            new CalendarOutputter(false).output(calendar, out);
        } catch (IOException | ValidationException e) {
            throw new IllegalStateException("Could not write the calendar", e);
        }
        return out.toString();
    }
}
