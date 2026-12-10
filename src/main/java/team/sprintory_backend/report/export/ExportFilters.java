package team.sprintory_backend.report.export;

import team.sprintory_backend.exceptionHandler.BadRequestException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;

/** Parse only parameters applicable to the chosen report. Paging deliberately ignored for Time. */
record ExportFilters(Map<String, String> params) {
    void allow(String... keys) {
        Set<String> allowed = Set.of(keys);
        for (String key : params.keySet())
            if (!key.equals("format") && !allowed.contains(key)) throw new BadRequestException("Unknown export filter: " + key);
    }
    String text(String key) { String value = params.get(key); return value == null || value.isBlank() ? null : value; }
    Long id(String key) {
        try { String value = text(key); if (value == null) return null;
            long id = Long.parseLong(value); if (id > 0) return id;
        } catch (NumberFormatException ignored) { }
        throw new BadRequestException("Invalid value for '" + key + "'.");
    }
    Long requiredId(String key) {
        Long result = id(key);
        if (result == null) throw new BadRequestException("Provide '" + key + "'.");
        return result;
    }
    LocalDate date(String key) {
        try { String value = text(key); return value == null ? null : LocalDate.parse(value); }
        catch (DateTimeParseException e) { throw new BadRequestException("Invalid value for '" + key + "'."); }
    }
    int integer(String key, int fallback) {
        try { String value = text(key); return value == null ? fallback : Integer.parseInt(value); }
        catch (NumberFormatException e) { throw new BadRequestException("Invalid value for '" + key + "'."); }
    }
    String grouping() {
        String value = text("groupBy");
        if (value == null || value.equals("task")) return "task";
        if (value.equals("day")) return "day";
        throw new BadRequestException("Invalid 'groupBy': use task or day.");
    }
}
