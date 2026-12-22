package team.sprintory_backend.config;

import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.jackson.TypeNameResolver;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Pageable;
import team.sprintory_backend.security.auth.AuthCookieFactory;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * The generated API documentation: Swagger UI at {@code /swagger-ui.html}, JSON at
 * {@code /v3/api-docs}. Off in production, where springdoc's own beans do not exist either.
 *
 * <p>A controller names its group with {@code @Tag(name = ...)}; the group's description and
 * contract link are in {@link #groups()}, which also sets the order on the page.
 */
@Configuration
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", matchIfMissing = true)
public class OpenApiConfig {

    private static final String DOCS = "https://github.com/ahmedelkhalifa/Sprintory_Backend/blob/main/docs/";

    private static final String INTRO = """
            Sprintory is a project management platform: workspaces, teams, Scrum and Kanban projects, \
            tasks, sprints and reports. This page is generated from the code and shows the shape of every \
            REST endpoint. The rules, permissions and error codes are in the contract linked from each group.

            ### Logging in
            1. Run `POST /api/v1/auth/login` (group **Authentication**) with your email and password.
            2. The browser stores the `access_token` cookie and sends it with every later call.
            3. After 15 minutes calls answer 401: run `POST /api/v1/auth/refresh`, or log in again.

            The **Authorize** button does not work here, because browsers do not let a page set cookies. \
            Endpoints without a lock need no login.

            ### Not listed
            - Sending, editing and deleting chat messages (STOMP over the WebSocket `/ws/chat`): \
            [project-chat-docs.md](%1$sproject-chat-docs.md).
            - Google sign-in, which is a browser redirect: [auth-endpoints.md](%1$sauth-endpoints.md).

            ### Errors
            Every error has the same body ([api-conventions.md §4](%1$sapi-conventions.md#4-standard-error-responses)), \
            so it is not repeated on each endpoint. `fieldErrors` appears only for validation errors.
            ```json
            {
              "timestamp": "2026-10-19T12:30:00Z",
              "status": 400,
              "code": "VALIDATION_ERROR",
              "message": "Request validation failed",
              "path": "/api/v1/projects",
              "fieldErrors": { "name": "must not be blank" }
            }
            ```
            """.formatted(DOCS);

    static {
        SpringDocUtils.getConfig()
                .replaceParameterObjectWithClass(Pageable.class, PageParams.class)
                // springdoc does not know Jackson 3's JsonNode and would list its getters as fields
                .replaceWithSchema(JsonNode.class, new ObjectSchema());
    }

    /** What a paged endpoint really reads from {@link Pageable}: {@code ?sort=} is ignored. */
    @ParameterObject
    private record PageParams(
            @Parameter(description = "Page number, starting at 0",
                    schema = @Schema(type = "integer", minimum = "0", defaultValue = "0")) Integer page,
            @Parameter(description = "Items per page",
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20")) Integer size) {
    }

    @Bean
    OpenAPI sprintoryApi() {
        return new OpenAPI()
                .info(new Info().title("Sprintory API").version("v1").description(INTRO))
                .components(new Components().addSecuritySchemes(AuthCookieFactory.ACCESS_COOKIE,
                        new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.COOKIE)
                                .name(AuthCookieFactory.ACCESS_COOKIE)
                                .description("Set by POST /api/v1/auth/login; it cannot be entered here.")))
                .addSecurityItem(new SecurityRequirement().addList(AuthCookieFactory.ACCESS_COOKIE))
                .tags(groups());
    }

    /** In the order of the page. */
    private static List<Tag> groups() {
        return List.of(
                group("Authentication", "Register, log in and out, verify an email, reset a password.", "auth-endpoints.md"),
                group("Workspaces", "Workspaces, their members and invitations.", "workspaces-docs.md"),
                group("Teams", "Teams of a workspace and their members.", "teams-docs.md"),
                group("Projects", "Projects, their settings, members, roles and board.", "projects-docs.md"),
                group("Board columns", "Add, change, order and delete the columns of a board.", "board-docs.md"),
                group("Project lifecycle", "Complete, archive, restore and reopen a project; closure summaries and handover exports.",
                        "project-lifecycle-docs.md"),
                group("Project charter", "Goals, scope and stakeholders of a project.", "project-charter-docs.md"),
                group("Assistant", "Rule-based insights, explanations and personal dismissals; proposals to apply or cancel; the workspace's assistant settings and usage.", "ai-docs.md"),
                group("Project health", "The health label and its signals.", "project-health-docs.md"),
                group("Tasks", "Tasks, subtasks, board and backlog order, history.", "tasks-docs.md"),
                group("Dependencies", "Which task blocks which.", "dependencies-docs.md"),
                group("Comments", "Comments on a task.", "comments-docs.md"),
                group("Mentions", "The people and teams that can be mentioned.", "mentions-docs.md"),
                group("Attachments", "Files attached to a task.", "attachments-docs.md"),
                group("Project files", "Files of the whole project, attached to tasks and sprints without re-uploading.",
                        "project-files-docs.md"),
                group("Avatars and logos", "User avatars, project logos and workspace logos.", "images-docs.md"),
                group("Chat", "Chat channels, their history and unread counts, and the token that opens the chat WebSocket.",
                        "project-chat-docs.md"),
                group("Sprints", "Plan, start, close and cancel sprints; burndown and velocity ([burndown-docs.md](%sburndown-docs.md))."
                        .formatted(DOCS), "sprints-docs.md"),
                group("Retrospectives", "Sprint retrospectives: cards, votes and action items.", "retrospectives-docs.md"),
                group("Milestones", "Milestones, their progress and linked tasks.", "milestones-docs.md"),
                group("Schedule", "The Gantt chart's tasks, dependencies and milestones.", "schedule-docs.md"),
                group("Allocations and workload", "Who is allocated to what, and how loaded they are ([workload-docs.md](%sworkload-docs.md))."
                        .formatted(DOCS), "allocations-docs.md"),
                group("Time logging", "Time entries on tasks, and the time report ([time-reporting-docs.md](%stime-reporting-docs.md))."
                        .formatted(DOCS), "time-logging-docs.md"),
                group("Reports", "Progress, sprint and workload history reports; PDF and CSV exports ([report-exports-docs.md](%sreport-exports-docs.md))."
                        .formatted(DOCS), "reports-docs.md"),
                group("Search", "Search across everything the user can see.", "search-docs.md"),
                group("Notifications", "The bell, its live stream, preferences and watched tasks.", "notifications-docs.md"),
                group("Audit log", "Who changed what in a workspace.", "audit-log-docs.md"),
                group("GitHub integration", "Connected repositories; branches, pull requests and commits on tasks.", "integrations-docs.md"),
                group("Slack integration", "Connected Slack channels, authorization and event/file switches.", "slack-docs.md"),
                group("Calendar feeds", "Calendar subscriptions (iCalendar).", "integrations-docs.md"),
                group("Jira import", "One-time Jira migration and repair of its texts ([jira-format-repair-docs.md](%sjira-format-repair-docs.md)). Off unless enabled on the server."
                        .formatted(DOCS), "jira-import-docs.md"));
    }

    private static Tag group(String name, String description, String contract) {
        return new Tag().name(name).description(description)
                .externalDocs(new ExternalDocumentation().description(contract).url(DOCS + contract));
    }

    /**
     * Names a nested type after its parent ({@code WorkloadResponse.Person}). By default only
     * "Person" is used, and the nested types that share a name overwrite each other.
     * First in the order, because springdoc asks the converter it registered last first, and
     * this one answers for every type.
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    ModelResolver modelResolver(ObjectMapperProvider mappers) {
        return new ModelResolver(mappers.jsonMapper(), new TypeNameResolver() {
            @Override
            protected String getNameOfClass(Class<?> type) {
                Class<?> parent = type.getEnclosingClass();
                return parent == null ? type.getSimpleName() : getNameOfClass(parent) + "." + type.getSimpleName();
            }
        }).openapi31(mappers.isOpenapi31());
    }

    /** springdoc shows 200 for {@code ResponseEntity<Void>}; ours answer 204. */
    @Bean
    OperationCustomizer noContentResponses() {
        return (operation, handler) -> {
            if (ResolvableType.forMethodReturnType(handler.getMethod()).getGeneric(0).resolve() == Void.class) {
                ApiResponse ok = operation.getResponses().remove("200");
                if (ok != null) {
                    operation.getResponses().addApiResponse("204", ok.description("No Content"));
                }
            }
            return operation;
        };
    }
}
