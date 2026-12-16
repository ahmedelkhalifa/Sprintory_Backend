package team.sprintory_backend.slack.services;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Only explicit display fields are accepted; no rich text or arbitrary provider payload. */
public final class SlackMessages {
    private SlackMessages() {
    }

    private static final Pattern EMAIL = Pattern.compile("(?iu)[\\p{L}\\p{N}._%+!#$&'*=/^`{|}~-]+@[\\p{L}\\p{N}.-]+\\.[\\p{L}]{2,}");
    private static final Pattern WEBHOOK = Pattern.compile("(?i)https?://hooks\\.slack(?:-gov)?\\.com/[^\\s<>]+");
    static String safe(String value) {
        if (value == null) {
            return "";
        }
        String s = WEBHOOK.matcher(value).replaceAll("[redacted]");
        s = EMAIL.matcher(s).replaceAll("[redacted]").replaceAll("[\\p{Cntrl}\\p{Cf}]", " ");
        if (s.length()>600) {
            s = s.substring(0, 600);
        }
        return s;
    }

    static String label(String value) {
        String s = safe(value);
        return s.length()>255 ?  s.substring(0, 255):s;
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static String task(String project, String key, String title, String action, String actor) {
        return "[" + safe(project) + "] " + safe(key) + " " + safe(title) + " " + action + " by " + safe(actor);
    }

    static String project(String project, String action, String actor) {
        return "[" + safe(project) + "] " + action + (actor == null ? "":" by " + safe(actor));
    }
    // Plain-text block displays literal user text; only the separate trusted link uses mrkdwn.
    static Map<String, Object> payload(String text, String link) {
        return Map.of("text", escape(text) + "\n" + link, "mrkdwn", false, "link_names", 0, "unfurl_links", false,
            "unfurl_media", false,
            "blocks", List.of(Map.of("type", "section", "text", Map.of("type", "plain_text", "text", text, "emoji",
            false)),
            Map.of("type", "section", "text", Map.of("type", "mrkdwn", "verbatim", true, "text", "<" + link + "|Open in Sprintory>"))));
    }
}
