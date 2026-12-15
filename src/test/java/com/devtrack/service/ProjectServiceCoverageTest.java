package com.devtrack.service;

import com.devtrack.dto.ProjectDeleteResponseDto;
import com.devtrack.dto.ProjectRequestDto;
import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.dto.ProjectUpdateRequestDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.ProjectMember;
import com.devtrack.entity.User;
import com.devtrack.enums.ProjectStatus;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.DateMismatchException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.mapper.ProjectMapper;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceCoverageTest {
    @Mock ProjectRepository projectRepository;
    @Mock UserRepository userRepository;
    @Mock ProjectMemberRepository projectMemberRepository;
    @Mock ProjectMapper projectMapper;
    @InjectMocks ProjectService projectService;

    User admin, manager, otherManager, developer;
    Project project;
    ProjectResponseDto response;

    @BeforeEach
    void setUp() {
        admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        otherManager = user("manager-2", "other@example.com", UserRole.MANAGER);
        developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        project = new Project();
        project.setId("project-1");
        project.setName("DevTrack");
        project.setDescription("Tracker");
        project.setOwner(manager);
        project.setProjectStatus(ProjectStatus.ACTIVE);
        response = new ProjectResponseDto();
        response.setId("project-1");
        response.setName("DevTrack");
        response.setProjectStatus(ProjectStatus.ACTIVE);
    }

    private User user(String id, String email, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(role.name());
        user.setRole(role);
        return user;
    }

    private void authenticate(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getEmail(), "credentials"));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(user);
    }

    @AfterEach
    void cleanContext() { SecurityContextHolder.clearContext(); }

    @Test
    void createProjectValidatesDatesMapsAndPersistsForCurrentUser() {
        authenticate(manager);
        ProjectRequestDto request = new ProjectRequestDto("DevTrack", "Tracker",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1));
        when(projectMapper.toEntity(request, manager)).thenReturn(project);
        when(projectRepository.save(project)).thenReturn(project);
        when(projectMapper.toResponse(project)).thenReturn(response);

        assertSame(response, projectService.createProject(request));
        verify(projectRepository).save(project);
        verify(projectMapper).toResponse(project);
    }

    @Test
    void createProjectRejectsEndDateBeforeStartDateWithoutSaving() {
        ProjectRequestDto request = new ProjectRequestDto("DevTrack", "Tracker",
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1));

        assertThrows(DateMismatchException.class, () -> projectService.createProject(request));
        verifyNoInteractions(projectRepository, projectMapper);
    }

    @Test
    void getProjectByIdReturnsMappedProjectForAuthorizedMember() {
        authenticate(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(projectMapper.toResponse(project)).thenReturn(response);

        assertSame(response, projectService.getProjectById("project-1"));
    }

    @Test
    void getProjectByIdThrowsWhenProjectDoesNotExist() {
        authenticate(admin);
        when(projectRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> projectService.getProjectById("missing"));
        verify(projectMapper, never()).toResponse(any());
    }

    @Test
    void getProjectByIdDeniesUnrelatedManager() {
        authenticate(otherManager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));

        assertThrows(AccessDeniedException.class, () -> projectService.getProjectById("project-1"));
        verify(projectMapper, never()).toResponse(any());
    }

    @Test
    void updateProjectUpdatesAllMutableFieldsForOwner() {
        authenticate(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        ProjectUpdateRequestDto update = new ProjectUpdateRequestDto("Updated", "New description",
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 1), ProjectStatus.COMPLETED);
        when(projectMapper.toResponse(project)).thenReturn(response);

        assertSame(response, projectService.updateProjectById("project-1", update));
        assertEquals("Updated", project.getName());
        assertEquals("New description", project.getDescription());
        assertEquals(LocalDate.of(2026, 3, 1), project.getStartDate());
        assertEquals(LocalDate.of(2026, 4, 1), project.getEndDate());
        assertEquals(ProjectStatus.COMPLETED, project.getProjectStatus());
        verify(projectRepository, never()).save(any());
    }

    @Test
    void updateProjectRejectsInvalidDateRangeBeforeLoadingProject() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(manager.getEmail(), "credentials"));
        ProjectUpdateRequestDto update = new ProjectUpdateRequestDto("Updated", null,
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 3, 1), ProjectStatus.ACTIVE);

        assertThrows(DateMismatchException.class,
                () -> projectService.updateProjectById("project-1", update));
        verify(projectRepository, never()).findById(any());
    }

    @Test
    void updateProjectThrowsWhenProjectMissing() {
        authenticate(admin);
        when(projectRepository.findById("missing")).thenReturn(Optional.empty());
        ProjectUpdateRequestDto update = new ProjectUpdateRequestDto("Updated", null, null, null, ProjectStatus.ACTIVE);

        assertThrows(ResourceNotFoundException.class,
                () -> projectService.updateProjectById("missing", update));
    }

    @Test
    void updateProjectDeniesDifferentManager() {
        authenticate(otherManager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        ProjectUpdateRequestDto update = new ProjectUpdateRequestDto("Updated", null, null, null, ProjectStatus.ACTIVE);

        assertThrows(AccessDeniedException.class,
                () -> projectService.updateProjectById("project-1", update));
    }

    @Test
    void adminCanDeleteProjectAndReceivesDeletedRepresentation() {
        authenticate(admin);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(projectMapper.toResponse(project)).thenReturn(response);

        ProjectDeleteResponseDto result = projectService.deleteProjectById("project-1");

        assertTrue(result.isDeleted());
        assertSame(response, result.getProjectResponseDto());
        verify(projectRepository).deleteById("project-1");
    }

    @Test
    void deleteProjectDeniesUnrelatedManagerWithoutDeleting() {
        authenticate(otherManager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));

        assertThrows(AccessDeniedException.class, () -> projectService.deleteProjectById("project-1"));
        verify(projectRepository, never()).deleteById(any());
    }

    @Test
    void getAllProjectsReturnsAllProjectsForAdmin() {
        authenticate(admin);
        when(projectRepository.findAll()).thenReturn(List.of(project));
        when(projectMapper.toResponse(project)).thenReturn(response);

        assertEquals(List.of(response), projectService.getAllProjects());
        verify(projectRepository).findAll();
    }

    @Test
    void getAllProjectsReturnsOnlyOwnedProjectsForManager() {
        authenticate(manager);
        when(projectRepository.findByOwner_Id("manager-1")).thenReturn(List.of(project));
        when(projectMapper.toResponse(project)).thenReturn(response);

        assertEquals(List.of(response), projectService.getAllProjects());
    }

    @Test
    void getAllProjectsReturnsMembershipProjectsForDeveloper() {
        authenticate(developer);
        ProjectMember membership = new ProjectMember();
        membership.setProject(project);
        when(projectMemberRepository.findByUser_Id("developer-1")).thenReturn(List.of(membership));
        when(projectMapper.toResponse(project)).thenReturn(response);

        assertEquals(List.of(response), projectService.getAllProjects());
    }
}
