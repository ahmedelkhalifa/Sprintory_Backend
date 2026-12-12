package team.sprintory_backend.common;

import java.math.BigDecimal;

/** Spreadsheet formula protection shared by both report and handover exports. */
public final class CsvCells {
    private CsvCells() {}
    public static String safe(Object value) {
        if (value == null) return "";
        if (value instanceof BigDecimal decimal) return decimal.toPlainString();
        String text = value.toString();
        if (value instanceof CharSequence && !text.isEmpty()) {
            String trimmed = text.stripLeading();
            // Also protect leading whitespace/control characters and fullwidth formula prefixes.
            if ("\t\r\n".indexOf(text.charAt(0)) >= 0 || (!trimmed.isEmpty() && "=+-@＝＋－＠".indexOf(trimmed.charAt(0)) >= 0))
                return "'" + text;
        }
        return text;
    }
}
