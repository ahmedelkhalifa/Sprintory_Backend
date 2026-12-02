package team.sprintory_backend.jiraimport;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.common.richtext.RichTextParser;
import team.sprintory_backend.jiraimport.services.JiraDescriptionConverter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class JiraDescriptionConverterTest {
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final RichTextParser parser = new RichTextParser(mapper);
    private final JiraDescriptionConverter converter = new JiraDescriptionConverter(mapper, parser);

    @Test void wikiMarksAndBlocksUseTheActualRichTextContract() {
        String result = converter.convert("h3. Rules\n\n*bold _italic_* +underlined+ -struck- {{a_b}} [docs|https://example.com]\n"
                + "* First\n** Nested\n*# Numbered child\n* Last\n\n10. Ten\n11. Eleven\n14. Fourteen\n"
                + "{code:java}\n  int x = 1;\n{code}\nbq. Quote\n----");
        JsonNode doc = mapper.readTree(result);
        assertEquals("heading", doc.get("content").get(0).get("type").stringValue());
        assertTrue(result.contains("\"level\":3"));
        for (String type : new String[]{"bold", "italic", "underline", "strike", "code", "link", "bulletList", "orderedList", "blockquote", "horizontalRule", "codeBlock"})
            assertTrue(result.contains("\"type\":\"" + type + "\""), type);
        assertTrue(result.contains("\"start\":10"));
        assertTrue(result.contains("\"start\":14"));
        assertTrue(result.contains("  int x = 1;"));
        assertTrue(parser.parse(result).mentions().isEmpty());
    }

    @Test void rectangularTablesPreserveHeadersCellsAndInlineMarks() {
        String result = converter.convert("||*Field*||Description||\n|Key|{{a|b}}|\n|Link|[site|https://example.com]|");
        JsonNode table = mapper.readTree(result).get("content").get(0);
        assertEquals("table", table.get("type").stringValue());
        assertEquals(3, table.get("content").size());
        assertEquals("tableHeader", table.get("content").get(0).get("content").get(0).get("type").stringValue());
        assertEquals("tableCell", table.get("content").get(1).get("content").get(1).get("type").stringValue());
        assertTrue(result.contains("a|b"));
        assertTrue(result.contains("\"type\":\"bold\""));
        assertTrue(result.contains("https://example.com"));
    }

    @Test void unsafeAndUnrecognizedContentRemainsLiteral() {
        String source = "[bad|javascript:alert(1)] [~account:123] !image.png! <script>alert(1)</script> snake_case\n"
                + "||A||B||\n|Only one|\n{unknown}\n{{unclosed";
        String result = converter.convert(source);
        assertEquals(source, parser.parse(result).plainText());
        assertFalse(result.contains("\"type\":\"link\""));
        assertFalse(result.contains("\"type\":\"table\""));
        assertTrue(parser.parse(result).mentions().isEmpty());
    }

    @Test void commentsPreserveLiteralProvenanceAndFormatOnlyBody() {
        String raw = "05/Nov/26 8:16 PM;account_with_underscores;*Great!*\n# First\n# Second; more";
        String result = converter.convertComment(raw);
        assertTrue(result.contains("Imported from Jira (05/Nov/26 8:16 PM, account_with_underscores):"));
        assertTrue(result.contains("\"type\":\"bold\""));
        assertTrue(result.contains("\"type\":\"orderedList\""));
        assertTrue(result.contains("Second; more"));
        assertNotEquals(converter.legacyComment(raw), result);
        assertNull(converter.convert(" \n"));
        assertEquals(converter.legacy("Line one\nLine two"), converter.convert("Line one\nLine two"));
        assertEquals(converter.legacyComment("05/Nov/26 8:16 PM;person;Nice!"), converter.convertComment("05/Nov/26 8:16 PM;person;Nice!"));
    }
}
