package com.devtrack.service;

import com.devtrack.dto.UserResponseDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.ProjectMember;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.mapper.UserMapper;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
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
    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private ProjectMemberService projectMemberService;

    private User user(String id, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName(role.name() + "-" + id);
        user.setEmail(id + "@example.com");
        user.setRole(role);
        user.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        return user;
    }

    private Project project() {
        return project("project-1");
    }

    private Project project(String id) {
        Project project = new Project();
        project.setId(id);
        project.setName("DevTrack-" + id);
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
    void addsMultipleDevelopersToTheSameProject() {
        User manager = user("manager-1", UserRole.MANAGER);
        User firstDeveloper = user("developer-1", UserRole.DEVELOPER);
        User secondDeveloper = user("developer-2", UserRole.DEVELOPER);
        Project project = project();

        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(firstDeveloper));
        when(userRepository.findById("developer-2")).thenReturn(Optional.of(secondDeveloper));
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(false);
        when(projectMemberRepository.existsByProject_IdAndUser_Id("project-1", "developer-2"))
                .thenReturn(false);

        projectMemberService.addMember("project-1", "developer-1");
        projectMemberService.addMember("project-1", "developer-2");

        ArgumentCaptor<ProjectMember> captor = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberRepository, times(2)).save(captor.capture());
        List<ProjectMember> savedMembers = captor.getAllValues();

        assertEquals(2, savedMembers.size());
        assertTrue(savedMembers.stream().allMatch(member -> member.getProject() == project));
        assertTrue(savedMembers.stream().anyMatch(member -> member.getUser() == firstDeveloper));
        assertTrue(savedMembers.stream().anyMatch(member -> member.getUser() == secondDeveloper));
    }

    @Test
    void addsSameDeveloperToDifferentProjects() {
        User manager = user("manager-1", UserRole.MANAGER);
        User developer = user("developer-1", UserRole.DEVELOPER);
        Project firstProject = project("project-1");
        Project secondProject = project("project-2");

        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(firstProject));
        when(projectRepository.findById("project-2")).thenReturn(Optional.of(secondProject));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        when(projectMemberRepository.existsByProject_IdAndUser_Id(anyString(), eq("developer-1")))
                .thenReturn(false);

        projectMemberService.addMember("project-1", "developer-1");
        projectMemberService.addMember("project-2", "developer-1");

        ArgumentCaptor<ProjectMember> captor = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberRepository, times(2)).save(captor.capture());
        List<ProjectMember> savedMembers = captor.getAllValues();

        assertSame(developer, savedMembers.get(0).getUser());
        assertSame(developer, savedMembers.get(1).getUser());
        assertEquals(List.of(firstProject, secondProject),
                savedMembers.stream().map(ProjectMember::getProject).toList());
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
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        when(projectMemberRepository.findByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(Optional.of(member));

        projectMemberService.removeMember("project-1", "developer-1");

        verify(projectService).checkProjectManagementAccess(project, manager);
        verify(projectMemberRepository).delete(member);
    }

    @Test
    void removingDeveloperWhoIsNotProjectMemberThrowsAndDoesNotDelete() {
        User manager = user("manager-1", UserRole.MANAGER);
        User developer = user("developer-1", UserRole.DEVELOPER);
        Project project = project();

        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        when(projectMemberRepository.findByProject_IdAndUser_Id("project-1", "developer-1"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> projectMemberService.removeMember("project-1", "developer-1"));

        verify(projectMemberRepository, never()).delete(any(ProjectMember.class));
    }

    @Test
    void unrelatedManagerCannotRemoveProjectMembers() {
        User unrelatedManager = user("manager-2", UserRole.MANAGER);
        Project project = project();
        when(projectService.getCurrentUser()).thenReturn(unrelatedManager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        doThrow(new AccessDeniedException("Not allowed"))
                .when(projectService).checkProjectManagementAccess(project, unrelatedManager);

        assertThrows(AccessDeniedException.class,
                () -> projectMemberService.removeMember("project-1", "developer-1"));

        verifyNoInteractions(userRepository, projectMemberRepository);
    }

    @Test
    void listsProjectMembersAsUserResponseDtos() {
        User manager = user("manager-1", UserRole.MANAGER);
        User firstDeveloper = user("developer-1", UserRole.DEVELOPER);
        User secondDeveloper = user("developer-2", UserRole.DEVELOPER);
        Project project = project();

        ProjectMember firstMembership = new ProjectMember();
        firstMembership.setProject(project);
        firstMembership.setUser(firstDeveloper);
        ProjectMember secondMembership = new ProjectMember();
        secondMembership.setProject(project);
        secondMembership.setUser(secondDeveloper);

        UserResponseDto firstDto = new UserResponseDto(
                "developer-1", firstDeveloper.getName(), firstDeveloper.getEmail(),
                UserRole.DEVELOPER, firstDeveloper.getCreatedAt());
        UserResponseDto secondDto = new UserResponseDto(
                "developer-2", secondDeveloper.getName(), secondDeveloper.getEmail(),
                UserRole.DEVELOPER, secondDeveloper.getCreatedAt());

        when(projectService.getCurrentUser()).thenReturn(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(projectMemberRepository.findByProject_Id("project-1"))
                .thenReturn(List.of(firstMembership, secondMembership));
        when(userMapper.toResponse(firstDeveloper)).thenReturn(firstDto);
        when(userMapper.toResponse(secondDeveloper)).thenReturn(secondDto);

        List<UserResponseDto> result = projectMemberService.getProjectMembers("project-1");

        assertEquals(2, result.size());
        assertSame(firstDto, result.get(0));
        assertSame(secondDto, result.get(1));
        assertAll(
                () -> assertEquals("developer-1", result.get(0).getId()),
                () -> assertEquals(firstDeveloper.getName(), result.get(0).getName()),
                () -> assertEquals(firstDeveloper.getEmail(), result.get(0).getEmail()),
                () -> assertEquals(UserRole.DEVELOPER, result.get(0).getRole()),
                () -> assertEquals(firstDeveloper.getCreatedAt(), result.get(0).getCreatedAt()),
                () -> assertEquals("developer-2", result.get(1).getId()),
                () -> assertEquals(secondDeveloper.getName(), result.get(1).getName()),
                () -> assertEquals(secondDeveloper.getEmail(), result.get(1).getEmail()),
                () -> assertEquals(UserRole.DEVELOPER, result.get(1).getRole()),
                () -> assertEquals(secondDeveloper.getCreatedAt(), result.get(1).getCreatedAt())
        );
        verify(projectService).checkProjectAccess(project, manager);
        verify(userMapper).toResponse(firstDeveloper);
        verify(userMapper).toResponse(secondDeveloper);
    }
}
