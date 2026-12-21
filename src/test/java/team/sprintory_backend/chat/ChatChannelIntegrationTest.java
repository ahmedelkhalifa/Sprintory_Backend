package team.sprintory_backend.chat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.chat.exceptions.ChatChannelConflictException;
import team.sprintory_backend.chat.services.ChatChannelService;
import team.sprintory_backend.chat.services.ChatService;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.notification.services.NotificationService;
import team.sprintory_backend.notification.dto.NotificationTargetResponse;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChatChannelIntegrationTest extends AbstractIntegrationTest {
    @Autowired ChatChannelService channels;
    @Autowired ChatService chat;
    @Autowired ProjectService projectService;
    @Autowired team.sprintory_backend.project.services.ProjectLifecycleService lifecycle;
    @Autowired ProjectRepository projects;
    @Autowired ProjectMemberRepository projectMembers;
    @Autowired WorkspaceRepository workspaces;
    @Autowired WorkspaceMemberRepository workspaceMembers;
    @Autowired UserRepository users;
    @Autowired NotificationService notifications;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;

    private Workspace workspace;
    private User owner, dev, viewer;
    private Long project;

    @BeforeEach
    void setup() {
        workspace = workspaces.save(Workspace.builder().name("Channel tests")
                .slug("channel-" + UUID.randomUUID()).build());
        owner = person("owner");
        dev = person("dev");
        viewer = person("viewer");
        project = createProject("CHT");
        add(dev, ProjectRole.MEMBER);
        add(viewer, ProjectRole.VIEWER);
    }

    @AfterEach
    void cleanup() {
        jdbc.update("delete from workspaces where id = ?", workspace.getId());
    }

    @Test
    void defaultManagementAndIsolation() {
        var initial = channels.list(owner, project);
        assertEquals(1, initial.channels().size());
        Long general = initial.defaultChannelId();
        assertEquals("General", initial.channels().get(0).name());
        assertTrue(initial.canManage());

        var development = channels.create(owner, project, " Development ");
        assertEquals("Development", development.name());
        assertThrows(ChatChannelConflictException.class, () -> channels.create(owner, project, "development"));
        assertThrows(ChatChannelConflictException.class, () -> channels.rename(owner, project, general, "new"));
        assertThrows(ChatChannelConflictException.class, () -> channels.archive(owner, project, general, true));
        assertThrows(AccessDeniedException.class, () -> channels.create(dev, project, "Dev"));
        assertFalse(channels.list(viewer, project).canManage());
        assertFalse(channels.list(viewer, project).channels().get(0).canPost());

        var legacy = chat.send(owner, project, text("General only"));
        var message = chat.send(dev, project, development.id(), text("Development only"));
        assertEquals(general, legacy.channelId());
        assertEquals(List.of(legacy.id()), chat.history(viewer, project, null, 50)
                .messages().stream().map(m -> m.id()).toList());
        assertEquals(List.of(message.id()), chat.history(viewer, project, development.id(), null, null, 50)
                .messages().stream().map(m -> m.id()).toList());
        assertThrows(ResourceNotFoundException.class, () -> chat.edit(dev, project, message.id(), text("Wrong route")));
        assertThrows(ResourceNotFoundException.class, () -> chat.delete(owner, project, general, message.id()));
        Long another = createProject("OTH");
        assertThrows(ResourceNotFoundException.class, () -> chat.history(owner, another, development.id(), null, null, 50));

        assertEquals(development.id(), channels.rename(owner, project, development.id(), "Backend").id());
        channels.archive(owner, project, development.id(), true);
        assertThrows(ChatChannelConflictException.class, () -> chat.send(dev, project, development.id(), text("blocked")));
        assertThrows(ChatChannelConflictException.class, () -> chat.edit(dev, project, development.id(), message.id(), text("blocked")));
        assertThrows(ChatChannelConflictException.class, () -> chat.delete(dev, project, development.id(), message.id()));
        assertEquals(message.id(), chat.get(viewer, project, development.id(), message.id()).id());
        channels.archive(owner, project, development.id(), false);
        assertTrue(channels.list(dev, project).channels().stream()
                .filter(c -> c.id().equals(development.id())).findFirst().orElseThrow().canPost());
    }

    @Test
    void unreadIsPrivateMonotonicAndPreservedOnRestore() {
        var development = channels.create(owner, project, "Development");
        var general = chat.send(owner, project, text("General"));
        var first = chat.send(owner, project, development.id(), text("First"));
        var second = chat.send(owner, project, development.id(), text("Second"));
        chat.send(dev, project, development.id(), text("Own message"));
        assertEquals(3L, channels.list(dev, project).unreadCount());
        assertEquals(1L, channels.list(owner, project).unreadCount());
        assertEquals(4L, channels.list(viewer, project).unreadCount());
        assertEquals(1L, channels.markRead(dev, project, development.id(), first.id()).unreadCount());
        var read = channels.markRead(dev, project, development.id(), second.id());
        assertEquals(0L, read.unreadCount());
        assertEquals(1L, read.projectUnreadCount());
        assertEquals(second.id(), channels.markRead(dev, project, development.id(), first.id()).lastReadMessageId());
        assertThrows(ResourceNotFoundException.class,
                () -> channels.markRead(dev, project, development.id(), general.id()));
        channels.archive(owner, project, development.id(), true);
        assertEquals(1L, channels.list(viewer, project).unreadCount());
        channels.archive(owner, project, development.id(), false);
        assertEquals(4L, channels.list(viewer, project).unreadCount());
        chat.delete(owner, project, development.id(), second.id());
        assertEquals(3L, channels.list(viewer, project).unreadCount());
        assertEquals(1L, channels.workspaceUnread(dev, workspace.getId()).projects().get(0).unreadCount());

        User late = person("late");
        add(late, ProjectRole.MEMBER);
        assertEquals(0L, channels.list(late, project).unreadCount());
        chat.send(owner, project, development.id(), text("After joining"));
        assertEquals(1L, channels.list(late, project).unreadCount());
        projectService.removeMember(owner, project, dev.getId());
        assertThrows(ResourceNotFoundException.class, () -> channels.list(dev, project));
        assertEquals(0L, jdbc.queryForObject("select count(*) from project_chat_read_states where user_id = ? and project_id = ?",
                Long.class, dev.getId(), project));
    }

    @Test
    void mentionLinksToTheCorrectChannelAndDeletedTombstone() {
        Long channel = channels.create(owner, project, "Planning").id();
        var body = mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[
                  {"type":"mention","attrs":{"kind":"user","id":"%s","label":"dev"}}
                ]}]}
                """.formatted(dev.getId()));
        var message = chat.send(owner, project, channel, body);
        Long notificationId = jdbc.queryForObject("""
                select id from notifications where recipient_id = ? and type = 'MENTIONED'
                    and chat_channel_id = ? and chat_message_id = ?
                """, Long.class, dev.getId(), channel, message.id());
        var target = notifications.open(dev, notificationId);
        assertEquals(NotificationTargetResponse.Kind.CHAT, target.kind());
        assertEquals(channel, target.channelId());
        assertEquals(message.id(), target.messageId());
        chat.delete(owner, project, channel, message.id());
        channels.archive(owner, project, channel, true);
        assertTrue(chat.get(dev, project, channel, message.id()).deleted());
        assertEquals(message.id(), notifications.open(dev, notificationId).messageId());
        projectService.removeMember(owner, project, dev.getId());
        assertThrows(ResourceNotFoundException.class, () -> notifications.open(dev, notificationId));
    }

    @Test
    void archivedProjectKeepsHistoryAndOnlyPersonalReadsCanChange() {
        var c = channels.create(owner, project, "Planning");
        var message = chat.send(owner, project, c.id(), text("Before archive"));
        lifecycle.archive(owner, project, new team.sprintory_backend.project.dto.ArchiveProjectRequest(null));
        assertFalse(channels.list(owner, project).canManage());
        assertFalse(channels.list(dev, project).channels().stream()
                .filter(row -> row.id().equals(c.id())).findFirst().orElseThrow().canPost());
        assertThrows(team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException.class,
                () -> channels.create(owner, project, "Other"));
        assertThrows(team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException.class,
                () -> chat.send(owner, project, c.id(), text("No")));
        assertEquals(message.id(), chat.get(dev, project, c.id(), message.id()).id());
        assertEquals(0L, channels.markRead(dev, project, c.id(), message.id()).unreadCount());
    }

    private User person(String name) {
        User user = users.save(User.builder().firstName(name).lastName("Chat")
                .email(name + "-" + UUID.randomUUID() + "@example.com").enabled(true).build());
        workspaceMembers.save(WorkspaceMember.builder().workspace(workspace).user(user)
                .role(Role.WORKSPACE_MEMBER).build());
        return user;
    }

    private Long createProject(String key) {
        return projectService.create(owner, workspace.getId(),
                new CreateProjectRequest(key, key, ProjectTemplate.KANBAN, null)).id();
    }

    private void add(User user, ProjectRole role) {
        projectMembers.save(ProjectMember.builder().project(projects.getReferenceById(project))
                .user(user).roles(Set.of(role)).build());
    }

    private tools.jackson.databind.JsonNode text(String value) {
        return mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"%s"}]}]}
                """.formatted(value));
    }
}
