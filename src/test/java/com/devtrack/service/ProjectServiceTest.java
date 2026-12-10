package com.devtrack.service;

import com.devtrack.dto.ProjectRequestDto;
import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ProjectService projectService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, "test-credentials"));
    }

    private User user(String id, String email, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName(role.name());
        user.setEmail(email);
        user.setRole(role);
        return user;
    }

    @Test
    void createsProjectForCurrentManagerAndReturnsOwnerDetails() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        authenticateAs(manager.getEmail());
        when(userRepository.findByEmail(manager.getEmail())).thenReturn(manager);
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            project.setId("project-1");
            return project;
        });

        ProjectResponseDto response = projectService.createProject(
                new ProjectRequestDto("DevTrack", "Project management application"));

        assertEquals("project-1", response.getId());
        assertEquals("DevTrack", response.getName());
        assertEquals("Project management application", response.getDescription());
        assertEquals(manager.getId(), response.getOwnerId());
        assertEquals(manager.getName(), response.getOwnerName());

        org.mockito.ArgumentCaptor<Project> captor =
                org.mockito.ArgumentCaptor.forClass(Project.class);
        verify(projectRepository).save(captor.capture());
        assertSame(manager, captor.getValue().getOwner());
    }

    @Test
    void allowsAdminToAccessProjectRegardlessOfOwner() {
        User admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Project project = new Project();
        project.setOwner(manager);

        assertDoesNotThrow(() -> projectService.checkProjectAccess(project, admin));
    }

    @Test
    void allowsManagerToAccessOwnProject() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Project project = new Project();
        project.setOwner(manager);

        assertDoesNotThrow(() -> projectService.checkProjectAccess(project, manager));
    }

    @Test
    void deniesManagerAccessToAnotherManagersProject() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        User otherManager = user("manager-2", "other@example.com", UserRole.MANAGER);
        Project project = new Project();
        project.setOwner(otherManager);

        assertThrows(AccessDeniedException.class,
                () -> projectService.checkProjectAccess(project, manager));
    }

    @Test
    void deniesDeveloperAccessToProject() {
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Project project = new Project();
        project.setOwner(manager);

        assertThrows(AccessDeniedException.class,
                () -> projectService.checkProjectAccess(project, developer));
    }
}
