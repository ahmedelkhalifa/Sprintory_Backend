package team.sprintory_backend.jiraimport.services;

import org.springframework.stereotype.Component;
import team.sprintory_backend.common.richtext.RichTextParser;
import tools.jackson.databind.ObjectMapper;

/** Import descriptions and comments using the same allow-list as interactive rich text. */
@Component
public class JiraDescriptionConverter {
    private final ObjectMapper mapper;
    private final RichTextParser parser;

    public JiraDescriptionConverter(ObjectMapper mapper, RichTextParser parser) {
        this.mapper = mapper; this.parser = parser;
    }
    public String convert(String source) {
        var doc = JiraWikiMarkup.convert(source);
        return doc == null ? null : parser.parse(mapper.writeValueAsString(doc)).json();
    }
    public String legacy(String source) {
        // Preserve the exact old ObjectNode serialization for the compare-and-set repair.
        if (source == null || source.isBlank()) return null;
        var root = mapper.createObjectNode(); root.put("type", "doc");
        var paragraphs = root.putArray("content");
        for (String line : source.split("\\R", -1)) {
            var paragraph = paragraphs.addObject(); paragraph.put("type", "paragraph");
            if (!line.isEmpty()) {
                var value = paragraph.putArray("content").addObject();
                value.put("type", "text"); value.put("text", line);
            }
        }
        return mapper.writeValueAsString(root);
    }
    public record ImportedComment(String originalAuthor, String note, String body) {}
    public ImportedComment comment(String raw) {
        String[] parts = raw.split(";", 3);
        String date = parts.length == 3 ? parts[0] : "unknown date";
        String author = parts.length == 3 ? parts[1] : "unknown author";
        String body = parts.length == 3 ? parts[2] : raw;
        return new ImportedComment(author, "Imported from Jira (" + date + ", " + author + "):", body);
    }
    public String legacyComment(String raw) {
        var comment = comment(raw);
        return legacy(comment.note() + "\n" + comment.body());
    }
    public String convertComment(String raw) {
        var comment = comment(raw);
        // Metadata is always literal text; do not treat account IDs as formatting or mentions.
        var doc = mapper.readTree(legacy(comment.note()));
        var body = JiraWikiMarkup.convert(comment.body());
        if (body != null) {
            var content = (tools.jackson.databind.node.ArrayNode) doc.get("content");
            for (var child : mapper.readTree(mapper.writeValueAsString(body)).get("content")) content.add(child);
        }
        return parser.parse(mapper.writeValueAsString(doc)).json();
    }
}
