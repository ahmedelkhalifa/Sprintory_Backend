package team.sprintory_backend.ai.agent.proposals;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.common.richtext.RichTextParser;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Turns the model's plain text into the rich text of descriptions and comments (docs/ai-docs.md §15.4):
 * one paragraph per line, and {@code @[7]} mentions person 7. The model never writes TipTap JSON itself.
 */
@Component
@RequiredArgsConstructor
public class ProposalText {

    private static final Pattern MENTION = Pattern.compile("@\\[([0-9]{1,18})]");

    private final ObjectMapper mapper;
    private final RichTextParser parser;
    private final ProjectMemberRepository members;

    /** Null for a missing or blank text. Whether the mentioned people are members is checked by the service. */
    public String toRichText(AiToolContext context, String text) {
        return text == null || text.isBlank() ? null : toRichText(text, memberNames(context));
    }

    /** {@code names} gives the label stored in a mention, which is what a task description shows. */
    String toRichText(String text, Map<Long, String> names) {
        ObjectNode document = mapper.createObjectNode().put("type", "doc");
        ArrayNode paragraphs = document.putArray("content");
        text.lines().filter(line -> !line.isBlank()).forEach(line -> {
            ArrayNode content = paragraphs.addObject().put("type", "paragraph").putArray("content");
            Matcher mention = MENTION.matcher(line);
            int end = 0;
            while (mention.find()) {
                addText(content, line.substring(end, mention.start()));
                long userId = Long.parseLong(mention.group(1));
                content.addObject().put("type", "mention").putObject("attrs")
                        .put("kind", "user").put("id", String.valueOf(userId)).put("label", names.get(userId));
                end = mention.end();
            }
            addText(content, line.substring(end));
        });
        return parser.parse(mapper.writeValueAsString(document)).json();
    }

    /** The names of the project's members by user id. */
    Map<Long, String> memberNames(AiToolContext context) {
        return members.findAllWithUserAndRolesByProjectId(context.projectId()).stream()
                .collect(Collectors.toMap(member -> member.getUser().getId(),
                        member -> AuditTarget.displayName(member.getUser())));
    }

    private static void addText(ArrayNode content, String text) {
        if (!text.isEmpty()) content.addObject().put("type", "text").put("text", text);
    }
}
