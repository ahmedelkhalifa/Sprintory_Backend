package team.sprintory_backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The generated API documentation (config/OpenApiConfig) opens without login and is complete. */
class OpenApiDocsIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Test
    void everyEndpointHasASummaryAndADescribedGroup() throws Exception {
        String json = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
                .perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode api = JsonMapper.shared().readTree(json);

        Set<String> groups = new HashSet<>();
        for (JsonNode group : api.path("tags")) {
            if (!group.path("description").asString("").isBlank() && group.at("/externalDocs/url").isString()) {
                groups.add(group.path("name").asString());
            }
        }

        assertFalse(api.path("paths").isEmpty());
        List<String> problems = new ArrayList<>();
        api.path("paths").properties().forEach(path -> path.getValue().properties().forEach(method -> {
            String endpoint = method.getKey().toUpperCase() + " " + path.getKey();
            JsonNode operation = method.getValue();
            if (operation.path("summary").asString("").isBlank()) {
                problems.add(endpoint + " has no summary: add @Operation(summary = ...)");
            }
            for (JsonNode tag : operation.path("tags")) {
                if (!groups.contains(tag.asString())) {
                    problems.add(endpoint + " is in the group '" + tag.asString() + "', which is not in OpenApiConfig");
                }
            }
            for (JsonNode parameter : operation.path("parameters")) {
                if (parameter.path("name").asString().equals("sort")) {
                    problems.add(endpoint + " shows 'sort', which our lists ignore");
                }
            }
        }));
        assertEquals(List.of(), problems);
    }
}
