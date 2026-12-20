package team.sprintory_backend.ai.agent.proposals;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.common.richtext.RichTextDocument;
import team.sprintory_backend.common.richtext.RichTextMention;
import team.sprintory_backend.common.richtext.RichTextParser;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The model's plain text becomes the rich text of docs/mentions-docs.md §2 (docs/ai-docs.md §15.4). */
class ProposalTextTest {

    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final RichTextParser parser = new RichTextParser(mapper);

    @Test
    void eachLineIsAParagraphAndOnlyMentionsAreSpecial() {
        String json = new ProposalText(mapper, parser, null)
                .toRichText("Ask @[7] today.\n\n<b>Not HTML</b> \"quoted\" @Damir", Map.of(7L, "Damir Test"));

        RichTextDocument document = parser.parse(json);
        assertEquals(2, mapper.readTree(json).get("content").size(), "the blank line is dropped");
        assertEquals(Set.of(RichTextMention.user(7)), document.mentions());
        assertEquals("Ask @Damir Test today.\n<b>Not HTML</b> \"quoted\" @Damir", document.plainText());
    }
}
