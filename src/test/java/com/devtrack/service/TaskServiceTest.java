package com.devtrack.service;

import com.devtrack.dto.TaskRequestDto;
import com.devtrack.dto.TaskResponseDto;
import com.devtrack.dto.TaskUpdateRequestDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.ActivityLog;
import com.devtrack.entity.Task;
import com.devtrack.entity.User;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.DateMismatchException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.ActivityLogRepository;
import com.devtrack.repository.TaskRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ActivityLogRepository activityLogRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private TaskService taskService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getEmail(), "test-credentials"));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(user);
    }

    private User user(String id, String email, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName(role.name());
        user.setEmail(email);
        user.setRole(role);
        return user;
    }

    private Project project(User owner) {
        Project project = new Project();
        project.setId("project-1");
        project.setName("DevTrack");
        project.setOwner(owner);
        return project;
    }

    private Task task(Project project, User assignee) {
        Task task = new Task();
        task.setId("task-1");
        task.setTitle("Implement JWT");
        task.setDescription("Add token authentication");
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.HIGH);
        task.setProject(project);
        task.setAssignedUser(assignee);
        task.setCreatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        task.setUpdatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        return task;
    }

    @Test
    void createsTaskWithDefaultPriorityAndProjectDetails() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Project project = project(manager);
        authenticateAs(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task saved = invocation.getArgument(0);
            saved.setId("task-1");
            saved.onCreate(); // Simulate JPA @PrePersist in this unit test.
            return saved;
        });

        TaskResponseDto response = taskService.createTask(
                "project-1",
                new TaskRequestDto("Implement JWT", "Add token authentication",
                        null, LocalDate.of(2027, 1, 15), null));

        assertEquals("task-1", response.getId());
        assertEquals("Implement JWT", response.getTitle());
        assertEquals(TaskPriority.MEDIUM, response.getPriority());
        assertEquals(LocalDate.of(2027, 1, 15), response.getDueDate());
        assertNotNull(response.getCreatedAt());
        assertEquals("project-1", response.getProjectId());
        assertEquals("DevTrack", response.getProjectName());
        assertNull(response.getAssignedUserId());
        verify(projectService).checkProjectAccess(project, manager);
        verify(activityLogRepository).save(argThat(activity ->
                "TASK_CREATED".equals(activity.getAction())
                        && "task-1".equals(activity.getTask().getId())
                        && activity.getActor().equals(manager)));
    }

    @Test
    void createsTaskWithRequestedPriorityAndDeveloperAssignment() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        Project project = project(manager);
        authenticateAs(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task saved = invocation.getArgument(0);
            saved.onCreate(); // Simulate JPA @PrePersist in this unit test.
            return saved;
        });

        TaskResponseDto response = taskService.createTask(
                "project-1",
                new TaskRequestDto("Build API", "Create endpoints", TaskPriority.HIGH, null, "developer-1"));

        assertEquals(TaskPriority.HIGH, response.getPriority());
        assertEquals("developer-1", response.getAssignedUserId());
        assertEquals("DEVELOPER", response.getAssignedUserName());
        assertNotNull(response.getCreatedAt());
        verify(projectService).checkDeveloperMembership(
                project,
                developer
        );
        verify(notificationService).notifyAssignment(any(Task.class), eq(developer));
    }

    @Test
    void throwsWhenProjectDoesNotExist() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        authenticateAs(manager);
        when(projectRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> taskService.createTask("missing",
                        new TaskRequestDto("Task", null, null, null, null)));
        verifyNoInteractions(taskRepository);
    }

    @Test
    void rejectsAssignmentToNonDeveloperWhenCreatingTask() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        User anotherManager = user("manager-2", "other@example.com", UserRole.MANAGER);
        Project project = project(manager);
        authenticateAs(manager);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(userRepository.findById("manager-2")).thenReturn(Optional.of(anotherManager));
        doThrow(new IllegalArgumentException("Only developers can be assigned tasks"))
                .when(projectService).checkDeveloperMembership(project, anotherManager);

        assertThrows(IllegalArgumentException.class,
                () -> taskService.createTask("project-1",
                        new TaskRequestDto("Task", null, null, null, "manager-2")));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void deniesDeveloperUpdatingAssignedTask() {
        User developer = user(
                "developer-1",
                "developer@example.com",
                UserRole.DEVELOPER
        );

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        Project project = project(manager);
        Task task = task(project, developer);

        authenticateAs(developer);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        doThrow(new AccessDeniedException("Access denied"))
                .when(projectService)
                .checkProjectAccess(project, developer);

        assertThrows(
                AccessDeniedException.class,
                () -> taskService.updateTask(
                        "task-1",
                        new TaskUpdateRequestDto(
                                "Changed",
                                null,
                                TaskStatus.DONE,
                                null,
                                null,
                                null
                        )
                )
        );

        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void deniesDeveloperUpdatingTaskAssignedToAnotherDeveloper() {
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        User otherDeveloper = user("developer-2", "other@example.com", UserRole.DEVELOPER);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Task task = task(project(manager), otherDeveloper);
        authenticateAs(developer);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));

        doThrow(new com.devtrack.exception.AccessDeniedException(
                "You don't have permission to access this project"))
                .when(projectService).checkProjectAccess(task.getProject(), developer);

        assertThrows(com.devtrack.exception.AccessDeniedException.class,
                () -> taskService.updateTask("task-1",
                        new TaskUpdateRequestDto("Changed", null, TaskStatus.DONE, null, null, "developer-2")));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void throwsWhenUpdatingTaskThatDoesNotExist() {
        User admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        authenticateAs(admin);
        when(taskRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> taskService.updateTask("missing",
                        new TaskUpdateRequestDto("Changed", null, null, null, null,null)));
    }

    @Test
    void assignsTaskToDeveloperForAuthorizedManager() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        Project project = project(manager);
        Task task = task(project, null);
        authenticateAs(manager);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponseDto response = taskService.assignTask("task-1", "developer-1");

        assertEquals("developer-1", response.getAssignedUserId());
        assertEquals("DEVELOPER", response.getAssignedUserName());
        verify(projectService).checkProjectAccess(project, manager);
        verify(projectService).checkDeveloperMembership(
                project,
                developer
        );
        verify(notificationService).notifyAssignment(task, developer);
    }

    @Test
    void rejectsAssigningTaskToUserWhoIsNotDeveloper() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        User admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        Task task = task(project(manager), null);
        authenticateAs(admin);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("admin-1")).thenReturn(Optional.of(admin));
        doThrow(new IllegalArgumentException("Only developers can be assigned tasks"))
                .when(projectService).checkDeveloperMembership(task.getProject(), admin);

        assertThrows(IllegalArgumentException.class,
                () -> taskService.assignTask("task-1", "admin-1"));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void returnsTasksUsingQueryForCurrentRole() {
        User admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);

        authenticateAs(admin);
        when(taskRepository.findAll()).thenReturn(List.of());
        assertTrue(taskService.getMyTasks().isEmpty());

        SecurityContextHolder.clearContext();
        authenticateAs(manager);
        when(taskRepository.findByProject_Owner_Id("manager-1")).thenReturn(List.of());
        assertTrue(taskService.getMyTasks().isEmpty());

        SecurityContextHolder.clearContext();
        authenticateAs(developer);
        when(taskRepository.findByAssignedUser_Id("developer-1")).thenReturn(List.of());
        assertTrue(taskService.getMyTasks().isEmpty());

        verify(taskRepository).findAll();
        verify(taskRepository).findByProject_Owner_Id("manager-1");
        verify(taskRepository).findByAssignedUser_Id("developer-1");
    }

    @Test
    void mapsAssignedUserAndProjectFieldsInTaskList() {
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        Project project = project(manager);
        Task task = task(project, developer);
        authenticateAs(developer);
        when(taskRepository.findByAssignedUser_Id("developer-1")).thenReturn(List.of(task));

        List<TaskResponseDto> response = taskService.getMyTasks();

        assertEquals(1, response.size());
        assertEquals("project-1", response.get(0).getProjectId());
        assertEquals("DevTrack", response.get(0).getProjectName());
        assertEquals("developer-1", response.get(0).getAssignedUserId());
        assertEquals("DEVELOPER", response.get(0).getAssignedUserName());
    }

    @Test
    void rejectsTaskCreationWhenDeveloperIsNotProjectMember() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        User developer = user(
                "developer-1",
                "developer@example.com",
                UserRole.DEVELOPER
        );

        Project project = project(manager);

        authenticateAs(manager);

        when(projectRepository.findById("project-1"))
                .thenReturn(Optional.of(project));

        when(userRepository.findById("developer-1"))
                .thenReturn(Optional.of(developer));

        doThrow(new AccessDeniedException(
                "Developer is not a member of this project"
        )).when(projectService)
                .checkDeveloperMembership(project, developer);

        assertThrows(
                AccessDeniedException.class,
                () -> taskService.createTask(
                        "project-1",
                        new TaskRequestDto(
                                "Implement JWT",
                                "Add token authentication",
                                TaskPriority.HIGH,
                                null,
                                "developer-1"
                        )
                )
        );

        verify(taskRepository, never())
                .save(any(Task.class));
    }

    @Test
    void rejectsReassignmentToDeveloperWhoIsNotProjectMember() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        User developer = user(
                "developer-1",
                "developer@example.com",
                UserRole.DEVELOPER
        );

        Project project = project(manager);
        Task task = task(project, null);

        authenticateAs(manager);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        when(userRepository.findById("developer-1"))
                .thenReturn(Optional.of(developer));

        doThrow(new AccessDeniedException(
                "Developer is not a member of this project"
        )).when(projectService)
                .checkDeveloperMembership(project, developer);

        assertThrows(
                AccessDeniedException.class,
                () -> taskService.assignTask("task-1", "developer-1")
        );

        verify(taskRepository, never())
                .save(any(Task.class));
    }

    @Test
    void assignedDeveloperUpdatesTaskStatusSuccessfully() {
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Task task = task(project(manager), developer);
        authenticateAs(developer);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponseDto response = taskService.updateTaskStatus("task-1", TaskStatus.IN_PROGRESS);

        assertEquals(TaskStatus.IN_PROGRESS, response.getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
        verify(taskRepository).save(task);
    }

    @Test
    void deniesUnassignedDeveloperFromUpdatingTaskStatus() {
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Task task = task(project(manager), null);
        authenticateAs(developer);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));

        assertThrows(com.devtrack.exception.AccessDeniedException.class,
                () -> taskService.updateTaskStatus("task-1", TaskStatus.DONE));

        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void throwsWhenUpdatingStatusForMissingTask() {
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        authenticateAs(developer);
        when(taskRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> taskService.updateTaskStatus("missing", TaskStatus.DONE));

        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void savesEveryValidTaskStatus() {
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Task task = task(project(manager), developer);
        authenticateAs(developer);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        for (TaskStatus status : TaskStatus.values()) {
            TaskResponseDto response = taskService.updateTaskStatus("task-1", status);

            assertEquals(status, response.getStatus());
            assertEquals(status, task.getStatus());
        }

        verify(taskRepository, times(TaskStatus.values().length)).save(task);
    }

    @Test
    void rejectsTaskCreationWhenDueDateIsBeforeToday() {
        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        Project project = project(manager);

        authenticateAs(manager);

        when(projectRepository.findById("project-1"))
                .thenReturn(Optional.of(project));

        TaskRequestDto request = new TaskRequestDto(
                "Implement JWT",
                "Add token authentication",
                TaskPriority.HIGH,
                LocalDate.now().minusDays(1),
                null
        );

        assertThrows(
                DateMismatchException.class,
                () -> taskService.createTask("project-1", request)
        );

        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void assignedDeveloperCanGetTheirTask() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        User developer = user(
                "developer-1",
                "developer@example.com",
                UserRole.DEVELOPER
        );

        Project project = project(manager);
        Task task = task(project, developer);

        authenticateAs(developer);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        TaskResponseDto response = taskService.getTaskById("task-1");

        assertEquals("task-1", response.getId());
        assertEquals("Implement JWT", response.getTitle());
        assertEquals("developer-1", response.getAssignedUserId());
    }
    @Test
    void deniesDeveloperFromGettingAnotherDevelopersTask() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        User developer1 = user(
                "developer-1",
                "developer1@example.com",
                UserRole.DEVELOPER
        );

        User developer2 = user(
                "developer-2",
                "developer2@example.com",
                UserRole.DEVELOPER
        );

        Project project = project(manager);
        Task task = task(project, developer2);

        authenticateAs(developer1);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        assertThrows(
                com.devtrack.exception.AccessDeniedException.class,
                () -> taskService.getTaskById("task-1")
        );
    }
    @Test
    void managerCanUpdateTaskDetails() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        Project project = project(manager);
        Task task = task(project, null);

        authenticateAs(manager);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TaskUpdateRequestDto request = new TaskUpdateRequestDto(
                "Updated task title",
                "Updated description",
                TaskStatus.IN_PROGRESS,
                TaskPriority.MEDIUM,
                LocalDate.of(2027, 1, 15),
                null
        );

        TaskResponseDto response = taskService.updateTask(
                "task-1",
                request
        );

        assertEquals("Updated task title", response.getTitle());
        assertEquals("Updated description", response.getDescription());
        assertEquals(TaskStatus.IN_PROGRESS, response.getStatus());
        assertEquals(TaskPriority.MEDIUM, response.getPriority());

        verify(taskRepository).save(task);
    }
    @Test
    void managerCanReassignTaskThroughUpdateTask() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        User developer = user(
                "developer-1",
                "developer@example.com",
                UserRole.DEVELOPER
        );

        Project project = project(manager);
        Task task = task(project, null);

        authenticateAs(manager);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        when(userRepository.findById("developer-1"))
                .thenReturn(Optional.of(developer));

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TaskUpdateRequestDto request = new TaskUpdateRequestDto(
                "Implement JWT",
                "Add token authentication",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                LocalDate.of(2027, 1, 15),
                "developer-1"
        );

        TaskResponseDto response = taskService.updateTask(
                "task-1",
                request
        );

        assertEquals("developer-1", response.getAssignedUserId());

        verify(projectService).checkDeveloperMembership(
                project,
                developer
        );

        verify(taskRepository).save(task);
    }
    @Test
    void rejectsReassignmentToDeveloperWhoIsNotProjectMemberDuringUpdate() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        User developer = user(
                "developer-1",
                "developer@example.com",
                UserRole.DEVELOPER
        );

        Project project = project(manager);
        Task task = task(project, null);

        authenticateAs(manager);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        when(userRepository.findById("developer-1"))
                .thenReturn(Optional.of(developer));

        doThrow(new AccessDeniedException("Developer is not a project member"))
                .when(projectService)
                .checkDeveloperMembership(project, developer);

        TaskUpdateRequestDto request = new TaskUpdateRequestDto(
                "Implement JWT",
                "Add token authentication",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                LocalDate.of(2027, 1, 15),
                "developer-1"
        );

        assertThrows(
                AccessDeniedException.class,
                () -> taskService.updateTask("task-1", request)
        );

        verify(taskRepository, never()).save(any(Task.class));
    }
    @Test
    void managerCanDeleteTask() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        Project project = project(manager);
        Task task = task(project, null);

        authenticateAs(manager);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        taskService.deleteTask("task-1");

        verify(projectService).checkProjectAccess(project, manager);
        verify(taskRepository).delete(task);
    }
    @Test
    void deniesManagerFromDeletingAnotherManagersTask() {

        User owner = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        User anotherManager = user(
                "manager-2",
                "another@example.com",
                UserRole.MANAGER
        );

        Project project = project(owner);
        Task task = task(project, null);

        authenticateAs(anotherManager);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        doThrow(new AccessDeniedException("Access denied"))
                .when(projectService)
                .checkProjectAccess(project, anotherManager);

        assertThrows(
                AccessDeniedException.class,
                () -> taskService.deleteTask("task-1")
        );

        verify(taskRepository, never()).delete(any(Task.class));
    }
    @Test
    void throwsWhenDeletingMissingTask() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        authenticateAs(manager);

        when(taskRepository.findById("missing"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> taskService.deleteTask("missing")
        );

        verify(taskRepository, never()).delete(any(Task.class));
    }
    @Test
    void rejectsTaskUpdateWhenDueDateIsBeforeTaskCreationDate() {

        User manager = user(
                "manager-1",
                "manager@example.com",
                UserRole.MANAGER
        );

        Project project = project(manager);
        Task task = task(project, null);

        authenticateAs(manager);

        when(taskRepository.findById("task-1"))
                .thenReturn(Optional.of(task));

        TaskUpdateRequestDto request = new TaskUpdateRequestDto(
                "Updated title",
                "Updated description",
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                LocalDate.of(2026, 11, 30),
                null
        );

        assertThrows(
                DateMismatchException.class,
                () -> taskService.updateTask("task-1", request)
        );

        verify(taskRepository, never()).save(any(Task.class));
    }


    @Test
    void adminCanSearchTasksAndReceivesPageMetadata() {
        User admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Task task = task(project(manager), null);
        authenticateAs(admin);

        when(taskRepository.findAll(
                any(Specification.class),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(task), PageRequest.of(0, 10), 1));

        Page<TaskResponseDto> result = taskService.searchTasks(
                null, null, null, null, null,
                0, 10, "createdAt", "DESC"
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertEquals("task-1", result.getContent().get(0).getId());
        verify(taskRepository).findAll(
                any(Specification.class),
                any(Pageable.class)
        );
    }

    @Test
    void rejectsUnsupportedSortFieldBeforeQueryingRepository() {
        User admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        authenticateAs(admin);

        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> taskService.searchTasks(
                        null, null, null, null, null,
                        0, 10, "password", "ASC"
                )
        );

        verify(taskRepository, never()).findAll(
                any(Specification.class),
                any(Pageable.class)
        );
    }

    @Test
    void rejectsPageSizeAboveMaximumBeforeQueryingRepository() {
        User admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        authenticateAs(admin);

        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> taskService.searchTasks(
                        null, null, null, null, null,
                        0, 101, "createdAt", "DESC"
                )
        );

        verify(taskRepository, never()).findAll(
                any(Specification.class),
                any(Pageable.class)
        );
    }

    @Test
    void recordsStatusTransitionWithAuthenticatedActor() {
        User developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        User manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        Task task = task(project(manager), developer);
        authenticateAs(developer);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        taskService.updateTaskStatus("task-1", TaskStatus.IN_PROGRESS);

        verify(activityLogRepository).save(argThat(activity ->
                activity.getTask().equals(task)
                        && activity.getActor().equals(developer)
                        && "STATUS_CHANGED".equals(activity.getAction())
                        && "Status changed from TODO to IN_PROGRESS".equals(activity.getDescription())));
    }

}
