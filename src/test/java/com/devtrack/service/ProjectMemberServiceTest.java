package com.devtrack.service;

import com.devtrack.entity.Project;
import com.devtrack.entity.ProjectMember;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectMemberServiceTest {

    @Mock
    private ProjectMemberRepository projectMemberRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProjectService projectService;

    @InjectMocks
    private ProjectMemberService projectMemberService;

    private User user(String id, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName(role.name());
        user.setEmail(role.name().toLowerCase() + "@example.com");
        user.setRole(role);
        return user;
    }

    private Project project() {
        Project project = new Project();
        project.setId("project-1");
        project.setName("DevTrack");
        return project;
    }

    @Test
    void addsDeveloperAsProjectMemberAndSetsJoinedAt() {
        User manager = user("manager-1", UserRole.MANAGER);
        User developer = user("developer-1", UserRole.DEVELOPER);
        Project project = project();
        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(false);

        projectMemberService.addMember("project-1", "developer-1");

        verify(projectService).checkProjectManagementAccess(project, manager);
        ArgumentCaptor<ProjectMember> captor = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberRepository).save(captor.capture());
        ProjectMember saved = captor.getValue();
        assertSame(project, saved.getProject());
        assertSame(developer, saved.getUser());
        assertNotNull(saved.getJoinedAt());
        assertTrue(saved.getJoinedAt().isBefore(LocalDateTime.now().plusSeconds(1)));
    }

    @Test
    void throwsWhenProjectDoesNotExist() {
        when(projectService.getCurrentUser()).thenReturn(user("manager-1", UserRole.MANAGER));
        when(projectRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> projectMemberService.addMember("missing", "developer-1"));
        verifyNoInteractions(userRepository, projectMemberRepository);
    }

    @Test
    void throwsWhenUserDoesNotExist() {
        User manager = user("manager-1", UserRole.MANAGER);
        Project project = project();
        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> projectMemberService.addMember("project-1", "missing"));
        verify(projectService).checkProjectManagementAccess(project, manager);
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void rejectsNonDeveloperAsProjectMember() {
        User manager = user("manager-1", UserRole.MANAGER);
        User admin = user("admin-1", UserRole.ADMIN);
        Project project = project();
        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("admin-1")).thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class,
                () -> projectMemberService.addMember("project-1", "admin-1"));
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void rejectsDeveloperWhoIsAlreadyProjectMember() {
        User manager = user("manager-1", UserRole.MANAGER);
        User developer = user("developer-1", UserRole.DEVELOPER);
        Project project = project();
        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> projectMemberService.addMember("project-1", "developer-1"));
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void propagatesAccessDeniedWhenCurrentUserCannotManageProjectMembers() {
        User developer = user("developer-1", UserRole.DEVELOPER);
        Project project = project();
        when(projectService.getCurrentUser()).thenReturn(developer);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        doThrow(new AccessDeniedException("Not allowed"))
                .when(projectService).checkProjectManagementAccess(project, developer);

        assertThrows(AccessDeniedException.class,
                () -> projectMemberService.addMember("project-1", "another-developer"));
        verifyNoInteractions(userRepository, projectMemberRepository);
    }

    @Test
    void removesDeveloperFromProject() {

        User manager = user("manager-1", UserRole.MANAGER);
        User developer = user("developer-1", UserRole.DEVELOPER);
        Project project = project();

        ProjectMember member = new ProjectMember();
        member.setProject(project);
        member.setUser(developer);

        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1"))
                .thenReturn(Optional.of(project));
        when(userRepository.findById("developer-1"))
                .thenReturn(Optional.of(developer));
        when(projectMemberRepository
                .findByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(Optional.of(member));

        projectMemberService.removeMember("project-1", "developer-1");

        verify(projectService)
                .checkProjectManagementAccess(project, manager);

        verify(projectMemberRepository).delete(member);
    }
}
