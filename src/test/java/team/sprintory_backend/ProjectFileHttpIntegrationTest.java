package team.sprintory_backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import team.sprintory_backend.attachment.services.AttachmentCleanupJob;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.security.auth.AuthCookieFactory;
import team.sprintory_backend.security.jwt.JwtService;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Project files (docs/project-files-docs.md) and avatars and logos (docs/images-docs.md) over
 * real HTTP, on a disposable PostgreSQL migrated by Flyway up to V34. Docker must be running.
 * Nothing is rolled back, so every test builds its own workspace.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(PostgresTestConfiguration.class)
class ProjectFileHttpIntegrationTest {

    private static final byte[] PDF = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII);
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    @Value("${local.server.port}") private int port;
    @Value("${app.attachments.dir}") private String attachmentsDir;
    @Autowired private UserRepository users;
    @Autowired private WorkspaceRepository workspaces;
    @Autowired private WorkspaceMemberRepository workspaceMembers;
    @Autowired private ProjectMemberRepository projectMembers;
    @Autowired private ProjectRepository projects;
    @Autowired private ProjectService projectService;
    @Autowired private TaskApiService tasks;
    @Autowired private JwtService jwt;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AttachmentCleanupJob cleanup;

    private RestClient http;
    /** Created the project: its Project Manager. */
    private User owner;
    private User grace;
    private User mobeen;
    private User viewer;
    private User admin;
    /** In another workspace altogether. */
    private User stranger;
    private Long workspaceId;
    private Long projectId;
    private Long taskId;
    private Long otherTaskId;

    @BeforeEach
    void setUp() {
        http = RestClient.builder().baseUrl("http://localhost:" + port).build();
        String marker = UUID.randomUUID().toString().substring(0, 8);
        owner = user("Owner", marker);
        grace = user("Grace", marker);
        mobeen = user("Mobeen", marker);
        viewer = user("Vera", marker);
        admin = user("Adam", marker);
        stranger = user("Stan", marker);
        Workspace workspace = workspaces.save(Workspace.builder().name("Files").slug("pf-" + marker).build());
        workspaceId = workspace.getId();
        for (User u : List.of(owner, grace, mobeen, viewer)) {
            workspaceMembers.save(WorkspaceMember.builder().workspace(workspace).user(u).role(Role.WORKSPACE_MEMBER).build());
        }
        workspaceMembers.save(WorkspaceMember.builder().workspace(workspace).user(admin).role(Role.WORKSPACE_ADMIN).build());
        Workspace elsewhere = workspaces.save(Workspace.builder().name("Elsewhere").slug("pf-x-" + marker).build());
        workspaceMembers.save(WorkspaceMember.builder().workspace(elsewhere).user(stranger).role(Role.WORKSPACE_ADMIN).build());

        projectId = projectService.create(owner, workspaceId,
                new CreateProjectRequest("Files", "PF", ProjectTemplate.SCRUM, null)).id();
        member(grace, ProjectRole.MEMBER);
        member(mobeen, ProjectRole.MEMBER);
        member(viewer, ProjectRole.VIEWER);
        taskId = tasks.create(owner, projectId, new CreateTaskRequest("Login page", null, null, null, null, null, null)).id();
        otherTaskId = tasks.create(owner, projectId, new CreateTaskRequest("Logo", null, null, null, null, null, null)).id();
    }

    @Test
    void aProjectFileIsAttachedToASprintShownOnItsTasksAndDeletedEverywhere() {
        Response uploaded = upload(grace, "/api/v1/projects/" + projectId + "/files", "files", part("Brand.pdf", PDF));
        assertEquals(201, uploaded.status(), uploaded.text());
        long fileId = uploaded.json().get(0).get("id").asLong();
        long sprintId = sprintWith(taskId, otherTaskId);

        Response attached = json(grace, HttpMethod.POST, files(fileId) + "/tasks", "{\"sprintId\": " + sprintId + "}");
        assertEquals(200, attached.status(), attached.text());
        assertEquals(2, attached.json().get("attached").asInt());
        Response again = json(grace, HttpMethod.POST, files(fileId) + "/tasks", "{\"taskIds\": [" + taskId + "]}");
        assertEquals(1, again.json().get("alreadyAttached").asInt(), "attaching twice is safe");

        JsonNode item = send(viewer, HttpMethod.GET, taskAttachments(taskId), null).json().get(0);
        assertEquals("PROJECT", item.get("source").asString());
        assertEquals(fileId, item.get("id").asLong());
        assertFalse(item.get("canDelete").asBoolean(), "a Viewer cannot detach");
        assertEquals(2, send(viewer, HttpMethod.GET, files(fileId) + "/tasks", null).json().size());
        JsonNode listed = send(viewer, HttpMethod.GET, "/api/v1/projects/" + projectId + "/files?order=name", null).json();
        assertEquals(2, listed.get("content").get(0).get("attachedTaskCount").asInt());
        assertArrayEquals(PDF, send(viewer, HttpMethod.GET, files(fileId), null).body());

        assertError(send(mobeen, HttpMethod.DELETE, files(fileId), null), 403, "ACCESS_DENIED");
        assertEquals(204, send(owner, HttpMethod.DELETE, files(fileId), null).status());

        assertEquals(0, send(viewer, HttpMethod.GET, taskAttachments(taskId), null).json().size());
        assertError(send(viewer, HttpMethod.GET, files(fileId), null), 404, "RESOURCE_NOT_FOUND");
        assertEquals(2, jdbc.queryForObject("select count(*) from task_history where type = 'PROJECT_FILE_DETACHED'"
                + " and task_id in (?, ?)", Integer.class, taskId, otherTaskId));
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_log_entries where action = 'PROJECT_FILE_DELETED'"
                + " and project_id = ?", Integer.class, projectId));
    }

    @Test
    void anAvatarIsSeenByCoMembersWithAnETagAndHiddenFromStrangers() throws IOException {
        assertEquals(204, upload(grace, "/api/v1/users/me/avatar", "file", part("me.png", png(800, 400))).status());

        Response avatar = send(mobeen, HttpMethod.GET, "/api/v1/users/" + grace.getId() + "/avatar", null);
        assertEquals(200, avatar.status(), avatar.text());
        assertEquals("image/webp", avatar.headers().getContentType().toString());
        assertEquals("default-src 'none'; sandbox", avatar.headers().getFirst("Content-Security-Policy"));
        String etag = avatar.headers().getETag();
        assertNotNull(etag);

        Response unchanged = http.get().uri("/api/v1/users/" + grace.getId() + "/avatar")
                .header(HttpHeaders.COOKIE, cookie(mobeen)).header(HttpHeaders.IF_NONE_MATCH, etag)
                .exchange((req, res) -> new Response(res.getStatusCode().value(), res.getHeaders(), res.getBody().readAllBytes()));
        assertEquals(304, unchanged.status());

        assertError(send(stranger, HttpMethod.GET, "/api/v1/users/" + grace.getId() + "/avatar", null),
                404, "RESOURCE_NOT_FOUND");
        assertError(upload(viewer, "/api/v1/projects/" + projectId + "/logo", "file", part("logo.png", png(64, 64))),
                403, "ACCESS_DENIED");
        assertEquals(204, upload(owner, "/api/v1/projects/" + projectId + "/logo", "file", part("logo.png", png(64, 64))).status());
        assertEquals(200, send(grace, HttpMethod.GET, "/api/v1/projects/" + projectId + "/logo", null).status());
    }

    @Test
    void theNightlyCleanUpKeepsProjectFilesAvatarsAndLogosButNotAReplacedAvatar() throws IOException {
        upload(grace, "/api/v1/projects/" + projectId + "/files", "files", part("Brand.pdf", PDF));
        upload(grace, "/api/v1/users/me/avatar", "file", part("me.png", png(64, 64)));
        upload(admin, "/api/v1/workspaces/" + workspaceId + "/logo", "file", part("logo.png", png(64, 64)));
        String fileKey = jdbc.queryForObject("select storage_key from project_files where project_id = ?", String.class, projectId);
        String oldAvatar = key("select avatar_key from users where id = ?", grace.getId());
        String logo = key("select logo_key from workspaces where id = ?", workspaceId);
        upload(grace, "/api/v1/users/me/avatar", "file", part("new.png", png(64, 64)));
        String newAvatar = key("select avatar_key from users where id = ?", grace.getId());
        for (String key : List.of(fileKey, oldAvatar, logo, newAvatar)) {
            backdate(key); // old enough for the clean-up to look at
        }

        cleanup.run();

        assertTrue(Files.exists(filePath(fileKey)), "a project file is kept");
        assertTrue(Files.exists(filePath(logo)), "a workspace logo is kept");
        assertTrue(Files.exists(filePath(newAvatar)), "the current avatar is kept");
        assertFalse(Files.exists(filePath(oldAvatar)), "the replaced avatar is removed");
    }

    // --- helpers ---

    private record Response(int status, HttpHeaders headers, byte[] body) {
        String text() {
            return new String(body, StandardCharsets.UTF_8);
        }

        JsonNode json() {
            return JSON.readTree(body);
        }
    }

    /** A planned sprint holding the tasks, written directly: sprint planning is not under test here. */
    private long sprintWith(Long... taskIds) {
        Long sprintId = jdbc.queryForObject("insert into sprints (project_id, sprint_number, name) values (?, 1, 'Sprint 1')"
                + " returning id", Long.class, projectId);
        long position = 0;
        for (Long id : taskIds) {
            jdbc.update("update tasks set sprint_id = ?, sprint_position = ? where id = ?", sprintId, position += 1000, id);
        }
        return sprintId;
    }

    private Response upload(User as, String uri, String partName, ByteArrayResource file) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add(partName, file);
        HttpMethod method = uri.endsWith("/files") ? HttpMethod.POST : HttpMethod.PUT;
        return http.method(method).uri(uri).header(HttpHeaders.COOKIE, cookie(as))
                .contentType(MediaType.MULTIPART_FORM_DATA).body(parts)
                .exchange((req, res) -> new Response(res.getStatusCode().value(), res.getHeaders(), res.getBody().readAllBytes()));
    }

    private Response json(User as, HttpMethod method, String uri, String body) {
        return http.method(method).uri(uri).header(HttpHeaders.COOKIE, cookie(as))
                .contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange((req, res) -> new Response(res.getStatusCode().value(), res.getHeaders(), res.getBody().readAllBytes()));
    }

    private Response send(User as, HttpMethod method, String uri, Object ignored) {
        return http.method(method).uri(uri).header(HttpHeaders.COOKIE, cookie(as))
                .exchange((req, res) -> new Response(res.getStatusCode().value(), res.getHeaders(), res.getBody().readAllBytes()));
    }

    private String cookie(User as) {
        return AuthCookieFactory.ACCESS_COOKIE + "=" + jwt.generateAccessToken(as.getEmail());
    }

    private static void assertError(Response response, int status, String code) {
        assertEquals(status, response.status(), response.text());
        assertEquals(code, response.json().get("code").asString());
    }

    private static String files(long fileId) {
        return "/api/v1/project-files/" + fileId;
    }

    private String taskAttachments(Long id) {
        return "/api/v1/projects/" + projectId + "/tasks/" + id + "/attachments";
    }

    private String key(String sql, Long id) {
        return jdbc.queryForObject(sql, String.class, id);
    }

    private Path filePath(String key) {
        return Path.of(attachmentsDir).toAbsolutePath().normalize()
                .resolve(key.substring(0, 2)).resolve(key.substring(2, 4)).resolve(key);
    }

    private void backdate(String key) throws IOException {
        Files.setLastModifiedTime(filePath(key), FileTime.from(Instant.now().minus(Duration.ofDays(2))));
    }

    private static ByteArrayResource part(String fileName, byte[] content) {
        return new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };
    }

    private User user(String firstName, String marker) {
        return users.save(User.builder().firstName(firstName).lastName("Test")
                .email(firstName.toLowerCase() + "-pf-" + marker + "@example.com").enabled(true).build());
    }

    private void member(User user, ProjectRole role) {
        projectMembers.save(ProjectMember.builder().project(projects.getReferenceById(projectId))
                .user(user).roles(Set.of(role)).build());
    }

    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, ((x * 255 / width) << 16) | ((y * 255 / height) << 8));
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
