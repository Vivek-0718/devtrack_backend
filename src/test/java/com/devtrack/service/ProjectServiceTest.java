package com.devtrack.service;

import com.devtrack.entity.Project;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import com.devtrack.service.ProjectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @InjectMocks
    private ProjectService projectService;

    private User admin;
    private User manager;
    private User anotherManager;
    private User developer;
    private Project project;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId("admin-1");
        admin.setRole(UserRole.ADMIN);

        manager = new User();
        manager.setId("manager-1");
        manager.setRole(UserRole.MANAGER);

        anotherManager = new User();
        anotherManager.setId("manager-2");
        anotherManager.setRole(UserRole.MANAGER);

        developer = new User();
        developer.setId("developer-1");
        developer.setRole(UserRole.DEVELOPER);

        project = new Project();
        project.setId("project-1");
        project.setOwner(manager);
    }

    @Test
    void adminCanManageProjectMembers() {
        assertDoesNotThrow(() ->
                projectService.checkProjectManagementAccess(project, admin)
        );
    }

    @Test
    void owningManagerCanManageProjectMembers() {
        assertDoesNotThrow(() ->
                projectService.checkProjectManagementAccess(project, manager)
        );
    }

    @Test
    void developerCannotManageProjectMembers() {
        assertThrows(AccessDeniedException.class, () ->
                projectService.checkProjectManagementAccess(project, developer)
        );
    }

    @Test
    void anotherManagerCannotManageProjectMembers() {
        User anotherManager = new User();
        anotherManager.setId("manager-2");
        anotherManager.setRole(UserRole.MANAGER);

        assertThrows(AccessDeniedException.class, () ->
                projectService.checkProjectManagementAccess(project, anotherManager)
        );
    }

    @Test
    void developerCanAccessProjectWhenTheyAreMember() {
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(true);

        assertDoesNotThrow(() ->
                projectService.checkProjectAccess(project, developer)
        );
    }

    @Test
    void developerCannotAccessProjectWhenTheyAreNotMember() {
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(false);

        assertThrows(AccessDeniedException.class, () ->
                projectService.checkProjectAccess(project, developer)
        );
    }

    @Test
    void developerCanBeAssignedWhenTheyAreProjectMember() {
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(true);

        assertDoesNotThrow(() ->
                projectService.checkDeveloperMembership(project, developer)
        );
    }

    @Test
    void rejectsNonDeveloperEvenWhenTheyAreProjectMember() {
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "manager-1"))
                .thenReturn(true);

        assertThrows(IllegalArgumentException.class, () ->
                projectService.checkDeveloperMembership(project, manager)
        );
    }

    @Test
    void rejectsDeveloperWhoIsNotProjectMember() {
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(false);

        assertThrows(AccessDeniedException.class, () ->
                projectService.checkDeveloperMembership(project, developer)
        );
    }

    @Test
    void reportsWhetherUserIsProjectMember() {
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(true);

        assertTrue(projectService.isProjectMember(project, developer));
        verify(projectMemberRepository).existsByProject_IdAndUser_Id("project-1", "developer-1");
    }

}
