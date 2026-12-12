package team.sprintory_backend.project.models;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static team.sprintory_backend.project.models.ProjectPermission.*;
import static team.sprintory_backend.project.models.ProjectRole.*;

/** The permission matrix (R03, story 6), checked cell by cell and against the acceptance criteria. */
class ProjectRoleTest {

    // --- the matrix ---

    @Test
    void everyRoleHasExactlyThePermissionsOfTheMatrix() {
        Map<ProjectRole, Set<ProjectPermission>> matrix = Map.of(
                PROJECT_MANAGER, EnumSet.of(VIEW_PROJECT, VIEW_WORK, EDIT_SETTINGS, ARCHIVE_PROJECT,
                        MANAGE_MEMBERS, MANAGE_ROLES, CONFIGURE_BOARD, CANCEL_SPRINTS, EDIT_TASKS, COMMENT,
                        MODERATE_COMMENTS, EDIT_CHARTER, LOG_TIME, TIME_VIEW_ALL, RETRO_MANAGE, RETRO_CONTRIBUTE, DEPENDENCY_MANAGE,
                        MILESTONE_MANAGE, MILESTONE_LINK, ALLOCATION_MANAGE, ALLOCATION_VIEW_ALL, ALLOCATION_VIEW_OWN,
                        INTEGRATION_MANAGE, CALENDAR_FEED),
                PRODUCT_OWNER, EnumSet.of(VIEW_PROJECT, VIEW_WORK, MANAGE_BACKLOG, CANCEL_SPRINTS, EDIT_TASKS, COMMENT,
                        EDIT_CHARTER, LOG_TIME, TIME_VIEW_ALL, RETRO_MANAGE, RETRO_CONTRIBUTE, DEPENDENCY_MANAGE,
                        MILESTONE_MANAGE, MILESTONE_LINK, ALLOCATION_VIEW_ALL, ALLOCATION_VIEW_OWN, CALENDAR_FEED),
                SCRUM_MASTER, EnumSet.of(VIEW_PROJECT, VIEW_WORK, MANAGE_SPRINTS, EDIT_TASKS, COMMENT, LOG_TIME, TIME_VIEW_ALL,
                        RETRO_MANAGE, RETRO_CONTRIBUTE, DEPENDENCY_MANAGE, MILESTONE_LINK, ALLOCATION_VIEW_ALL,
                        ALLOCATION_VIEW_OWN, CALENDAR_FEED),
                MEMBER, EnumSet.of(VIEW_PROJECT, VIEW_WORK, EDIT_TASKS, COMMENT, LOG_TIME, RETRO_CONTRIBUTE, DEPENDENCY_MANAGE,
                        MILESTONE_LINK, ALLOCATION_VIEW_OWN, CALENDAR_FEED),
                VIEWER, EnumSet.of(VIEW_PROJECT, VIEW_WORK));

        assertEquals(EnumSet.allOf(ProjectRole.class), matrix.keySet(), "every role is in the matrix");
        matrix.forEach((role, expected) -> assertEquals(expected, role.permissions(), role.name()));
    }

    @Test
    void workspaceAdminsManageProjectsButDoNotSeeTheirWork() {
        assertEquals(EnumSet.of(VIEW_PROJECT, EDIT_SETTINGS, ARCHIVE_PROJECT, MANAGE_MEMBERS, MANAGE_ROLES, CONFIGURE_BOARD,
                        ALLOCATION_MANAGE, INTEGRATION_MANAGE),
                ProjectPermission.WORKSPACE_ADMIN);
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(VIEW_WORK));
    }

    @Test
    void managerOwnerAndScrumMasterIncludeEveryMemberPermission() {
        for (ProjectRole role : List.of(PROJECT_MANAGER, PRODUCT_OWNER, SCRUM_MASTER)) {
            assertTrue(role.permissions().containsAll(MEMBER.permissions()), role.name());
        }
    }

    @Test
    void everyRoleCanSeeTheProjectAndItsWork() {
        for (ProjectRole role : ProjectRole.values()) {
            assertTrue(role.permissions().containsAll(Set.of(VIEW_PROJECT, VIEW_WORK)), role.name());
        }
    }

    @Test
    void onlyTheProductOwnerOrdersTheBacklogAndOnlyTheScrumMasterRunsSprints() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PRODUCT_OWNER, role.permissions().contains(MANAGE_BACKLOG), role.name());
            assertEquals(role == SCRUM_MASTER, role.permissions().contains(MANAGE_SPRINTS), role.name());
        }
    }

    @Test
    void permissionSetsCannotBeChanged() {
        assertThrows(UnsupportedOperationException.class, () -> MEMBER.permissions().add(MANAGE_ROLES));
        assertThrows(UnsupportedOperationException.class,
                () -> ProjectPermission.WORKSPACE_ADMIN.add(VIEW_WORK));
    }

    // --- combining roles ---

    @Test
    void permissionsOfCombinesAllRoles() {
        Set<ProjectPermission> combined = ProjectRole.permissionsOf(List.of(PRODUCT_OWNER, SCRUM_MASTER));

        assertEquals(EnumSet.of(VIEW_PROJECT, VIEW_WORK, MANAGE_BACKLOG, MANAGE_SPRINTS, CANCEL_SPRINTS,
                EDIT_TASKS, COMMENT, EDIT_CHARTER, LOG_TIME, TIME_VIEW_ALL, RETRO_MANAGE, RETRO_CONTRIBUTE, DEPENDENCY_MANAGE,
                MILESTONE_MANAGE, MILESTONE_LINK, ALLOCATION_VIEW_ALL, ALLOCATION_VIEW_OWN, CALENDAR_FEED), combined);
    }

    @Test
    void permissionsOfNoRolesIsEmpty() {
        assertTrue(ProjectRole.permissionsOf(List.of()).isEmpty());
    }

    @Test
    void permissionsOfReturnsACopyTheCallerMayChange() {
        Set<ProjectPermission> combined = ProjectRole.permissionsOf(List.of(VIEWER));
        combined.addAll(ProjectPermission.WORKSPACE_ADMIN);

        assertEquals(EnumSet.of(VIEW_PROJECT, VIEW_WORK), VIEWER.permissions(), "the role itself is untouched");
    }

    // --- story 6 acceptance criteria 10-13 ---

    @Test
    void productOwnerAndScrumMasterTogetherCanOrderTheBacklogAndStartASprint() {
        Set<ProjectPermission> both = ProjectRole.permissionsOf(List.of(PRODUCT_OWNER, SCRUM_MASTER));

        assertTrue(both.contains(MANAGE_BACKLOG));
        assertTrue(both.contains(MANAGE_SPRINTS));
    }

    @Test
    void productOwnerCanCreateAndEditTasks() {
        assertTrue(PRODUCT_OWNER.permissions().contains(EDIT_TASKS));
    }

    @Test
    void developerCannotStartOrCloseSprints() {
        assertFalse(MEMBER.permissions().contains(MANAGE_SPRINTS));
    }

    @Test
    void viewerCanOnlyLook() {
        assertFalse(VIEWER.permissions().contains(EDIT_TASKS));
        assertFalse(VIEWER.permissions().contains(COMMENT));
        assertFalse(VIEWER.permissions().contains(LOG_TIME));
        assertFalse(VIEWER.permissions().contains(DEPENDENCY_MANAGE));
    }

    // --- PMP-133 comments ---

    @Test
    void onlyTheProjectManagerModeratesComments() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PROJECT_MANAGER, role.permissions().contains(MODERATE_COMMENTS), role.name());
        }
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(MODERATE_COMMENTS), "admins do not see project work");
    }


    @Test
    void onlyPmAndScrumProductOwnerMayEditCharter() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PROJECT_MANAGER || role == PRODUCT_OWNER,
                    role.permissions().contains(EDIT_CHARTER), role.name());
        }
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(EDIT_CHARTER));
    }

    // --- PMP-41 cancel a sprint ---

    @Test
    void onlyTheProductOwnerAndProjectManagerCancelSprints() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PRODUCT_OWNER || role == PROJECT_MANAGER,
                    role.permissions().contains(CANCEL_SPRINTS), role.name());
        }
        assertFalse(SCRUM_MASTER.permissions().contains(CANCEL_SPRINTS), "the Scrum Master closes, never cancels");
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(CANCEL_SPRINTS), "admins do not see project work");
    }

    // --- PMP-44 retrospectives ---

    @Test
    void onlyTheManagerOwnerAndScrumMasterManageRetros() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PROJECT_MANAGER || role == PRODUCT_OWNER || role == SCRUM_MASTER,
                    role.permissions().contains(RETRO_MANAGE), role.name());
        }
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(RETRO_MANAGE), "admins do not see project work");
    }

    @Test
    void everyoneButTheViewerContributesToRetros() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role != VIEWER, role.permissions().contains(RETRO_CONTRIBUTE), role.name());
        }
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(RETRO_CONTRIBUTE), "admins do not see project work");
    }

    // --- PMP-46 milestones ---

    @Test
    void onlyTheProjectManagerAndProductOwnerManageMilestones() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PROJECT_MANAGER || role == PRODUCT_OWNER,
                    role.permissions().contains(MILESTONE_MANAGE), role.name());
        }
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(MILESTONE_MANAGE), "admins do not see project work");
    }

    @Test
    void everyoneButTheViewerLinksTasksToMilestones() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role != VIEWER, role.permissions().contains(MILESTONE_LINK), role.name());
        }
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(MILESTONE_LINK), "admins do not see project work");
    }

    // --- PMP-52 allocations ---

    @Test
    void onlyTheProjectManagerAndWorkspaceAdminsManageAllocationsAndEveryoneButTheViewerCanBeAllocated() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PROJECT_MANAGER, role.permissions().contains(ALLOCATION_MANAGE), role.name());
            assertEquals(role != VIEWER, role.permissions().contains(ALLOCATION_VIEW_OWN), role.name());
        }
        assertTrue(ProjectPermission.WORKSPACE_ADMIN.contains(ALLOCATION_MANAGE), "criterion 8");
    }

    // --- PMP-58 integrations ---

    @Test
    void onlyTheProjectManagerAndWorkspaceAdminsManageIntegrationsAndEveryoneButTheViewerHasAProjectFeed() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PROJECT_MANAGER, role.permissions().contains(INTEGRATION_MANAGE), role.name());
            assertEquals(role != VIEWER, role.permissions().contains(CALENDAR_FEED), role.name());
        }
        assertTrue(ProjectPermission.WORKSPACE_ADMIN.contains(INTEGRATION_MANAGE));
        assertFalse(ProjectPermission.WORKSPACE_ADMIN.contains(CALENDAR_FEED), "admins do not see project work");
    }

    // --- story 6 acceptance criterion 14 ---

    @Test
    void onlyTheProjectManagerChangesRoles() {
        for (ProjectRole role : ProjectRole.values()) {
            assertEquals(role == PROJECT_MANAGER, role.permissions().contains(MANAGE_ROLES), role.name());
        }
    }
}