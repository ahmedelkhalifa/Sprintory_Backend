package team.sprintory_backend.slack.services;

import team.sprintory_backend.slack.models.SlackEventKind;
import team.sprintory_backend.slack.repositories.SlackStore;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import team.sprintory_backend.notification.events.*;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.models.Workspace;
import tools.jackson.databind.ObjectMapper;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SlackEventListenerTest {
    SlackStore store;SlackClient client;SlackEventListener listener;Project project;Task task;User actor;
    @BeforeEach void fixture(){
        store=mock(SlackStore.class);client=mock(SlackClient.class);when(client.configured()).thenReturn(true);
        listener=new SlackEventListener(store,client,new ObjectMapper(),"https://sprintory.example",
                "/custom/{workspaceId}/{projectId}/work/{taskId}", "/custom/{workspaceId}/{projectId}");
        project=Project.builder().id(1L).name("Project").workspace(Workspace.builder().id(2L).name("Workspace").build()).template(ProjectTemplate.SCRUM).build();
        actor=User.builder().id(3L).firstName("Sara").lastName("Example").build();
        task=Task.builder().id(4L).project(project).key("PR-4").title("Task").assignee(actor).build();
    }
    @Test void createWithAssigneeEnqueuesOnceButLaterAssignmentEnqueuesAgain(){
        listener.on(new TaskCreated(task,actor));listener.on(new TaskAssigned(task,actor,actor,true));
        verify(store).enqueue(eq(1L),eq(SlackEventKind.TASK_CREATED_ASSIGNED),eq(false),contains("was created and assigned"),isNull());
        verifyNoMoreInteractions(store);
        listener.on(new TaskAssigned(task,actor,actor,false));
        verify(store).enqueue(eq(1L),eq(SlackEventKind.TASK_CREATED_ASSIGNED),eq(false),contains("was assigned"),isNull());
    }
    @Test void multipleNewAssigneesEnqueueOneSlackMessage(){
        User other=User.builder().id(8L).firstName("Other").build();
        listener.on(new TaskAssigned(task,actor,actor,false,true));
        listener.on(new TaskAssigned(task,actor,other,false,false));
        verify(store,times(1)).enqueue(eq(1L),eq(SlackEventKind.TASK_CREATED_ASSIGNED),eq(false),contains("was assigned"),isNull());
        verifyNoMoreInteractions(store);
    }
    @Test void onlyEnteringDoneIsPostedAndSubtaskIsFlagged(){
        task.setParent(Task.builder().id(9L).build());
        listener.on(new TaskStatusChanged(task,actor,"Sara","A","B",BoardColumnCategory.DONE,BoardColumnCategory.DONE));
        verifyNoInteractions(store);
        listener.on(new TaskStatusChanged(task,actor,"GitHub (PR #1)","A","B",BoardColumnCategory.IN_PROGRESS,BoardColumnCategory.DONE));
        verify(store).enqueue(eq(1L),eq(SlackEventKind.TASK_DONE),eq(true),contains("GitHub (PR #1)"),isNull());
    }
    @Test void closureCancelsOrdinaryMessagesButEnqueuesLifecycleAndRestoringIsDistinct(){
        project.setLifecycleStatus(ProjectLifecycleState.ARCHIVED);
        listener.on(new TaskCreated(task,actor));verifyNoInteractions(store);
        listener.on(new ProjectLifecycleChanged(project,actor,ProjectLifecycleState.ACTIVE,ProjectLifecycleState.ARCHIVED));
        verify(store).cancelOrdinary(1L);verify(store).enqueue(eq(1L),eq(SlackEventKind.LIFECYCLE),eq(false),contains("was archived"),isNull());
        project.setLifecycleStatus(ProjectLifecycleState.COMPLETED);
        listener.on(new ProjectLifecycleChanged(project,actor,ProjectLifecycleState.ARCHIVED,ProjectLifecycleState.COMPLETED));
        verify(store).enqueue(eq(1L),eq(SlackEventKind.LIFECYCLE),eq(false),contains("was restored"),isNull());
    }
    @Test void sprintEventsOnlyForScrumAndOverdueHasDailyKey(){
        project.setTemplate(ProjectTemplate.KANBAN);listener.on(new SprintStarted(project,actor,"S1"));verifyNoInteractions(store);
        project.setTemplate(ProjectTemplate.SCRUM);when(store.lockProject(1L)).thenReturn("ACTIVE");
        listener.on(new SprintOverdue(project,"S1",1));verify(store).enqueue(eq(1L),eq(SlackEventKind.SPRINT),eq(false),contains("overdue"),startsWith("overdue:"));
    }

    @Test
    void configuredTaskAndProjectPathsAreUsed() {
        listener.on(new TaskCreated(task, actor));
        verify(store).enqueue(eq(1L), eq(SlackEventKind.TASK_CREATED_ASSIGNED), eq(false),
                contains("https://sprintory.example/custom/2/1/work/4"), isNull());
        listener.on(new SprintStarted(project, actor, "S1"));
        verify(store).enqueue(eq(1L), eq(SlackEventKind.SPRINT), eq(false),
                contains("https://sprintory.example/custom/2/1"), isNull());
    }
}
