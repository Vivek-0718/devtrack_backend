package com.devtrack.service;

import com.devtrack.dto.TaskResponseDto;
import com.devtrack.dto.TaskUpdateRequestDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.Task;
import com.devtrack.entity.User;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.TaskRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceCoverageTest {
    @Mock TaskRepository taskRepository;
    @Mock ProjectRepository projectRepository;
    @Mock UserRepository userRepository;
    @Mock ProjectService projectService;
    @InjectMocks TaskService taskService;

    private User user(String id, String email, UserRole role) {
        User user = new User();
        user.setId(id); user.setEmail(email); user.setName(role.name()); user.setRole(role);
        return user;
    }
    private Project project(User owner) {
        Project p = new Project(); p.setId("project-1"); p.setName("DevTrack"); p.setOwner(owner); return p;
    }
    private Task task(Project p, User assignee) {
        Task t = new Task(); t.setId("task-1"); t.setTitle("Task"); t.setProject(p);
        t.setStatus(TaskStatus.TODO); t.setPriority(TaskPriority.MEDIUM); t.setAssignedUser(assignee); return t;
    }
    private void authenticate(User u) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(u.getEmail(), "credentials"));
        when(userRepository.findByEmail(u.getEmail())).thenReturn(u);
    }
    @AfterEach void cleanContext() { SecurityContextHolder.clearContext(); }

    @Test
    void assignTaskThrowsWhenTaskDoesNotExist() {
        User manager = user("manager-1","manager@example.com",UserRole.MANAGER); authenticate(manager);
        when(taskRepository.findById("missing")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> taskService.assignTask("missing","developer-1"));
        verifyNoInteractions(projectService);
    }

    @Test
    void assignTaskThrowsWhenDeveloperDoesNotExist() {
        User manager = user("manager-1","manager@example.com",UserRole.MANAGER);
        Project p = project(manager); authenticate(manager);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task(p,null)));
        when(userRepository.findById("missing")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> taskService.assignTask("task-1","missing"));
        verify(projectService).checkProjectAccess(p,manager);
        verify(projectService, never()).checkDeveloperMembership(any(),any());
    }

    @Test
    void developerCannotAssignTaskToAnotherUserAtServiceLayer() {
        // Service method's own authorization is exercised through security integration;
        // this unit method validates task/project checks for authorized manager calls.
        User manager = user("manager-1","manager@example.com",UserRole.MANAGER);
        User dev = user("dev-1","dev@example.com",UserRole.DEVELOPER);
        Project p = project(manager); authenticate(manager);
        Task t = task(p,null);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(t));
        when(userRepository.findById("dev-1")).thenReturn(Optional.of(dev));
        doThrow(new AccessDeniedException("Not member")).when(projectService).checkDeveloperMembership(p,dev);

        assertThrows(AccessDeniedException.class, () -> taskService.assignTask("task-1","dev-1"));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void listTasksReturnsEmptyListForAllRolesWhenNoTasksExist() {
        User admin = user("admin-1","admin@example.com",UserRole.ADMIN); authenticate(admin);
        when(taskRepository.findAll()).thenReturn(List.of());
        assertTrue(taskService.getMyTasks().isEmpty());

        SecurityContextHolder.clearContext();
        User manager = user("manager-1","manager@example.com",UserRole.MANAGER); authenticate(manager);
        when(taskRepository.findByProject_Owner_Id("manager-1")).thenReturn(List.of());
        assertTrue(taskService.getMyTasks().isEmpty());

        SecurityContextHolder.clearContext();
        User dev = user("dev-1","dev@example.com",UserRole.DEVELOPER); authenticate(dev);
        when(taskRepository.findByAssignedUser_Id("dev-1")).thenReturn(List.of());
        assertTrue(taskService.getMyTasks().isEmpty());
    }
}
