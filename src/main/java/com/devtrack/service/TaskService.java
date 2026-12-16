package com.devtrack.service;

import com.devtrack.dto.TaskRequestDto;
import com.devtrack.dto.TaskResponseDto;
import com.devtrack.dto.TaskUpdateRequestDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.Task;
import com.devtrack.entity.User;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.DateMismatchException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.TaskRepository;
import com.devtrack.repository.UserRepository;
import jakarta.persistence.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class TaskService {
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectService projectService;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository, UserRepository userRepository, ProjectService projectService) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectService = projectService;
    }


    private User getCurrentUser() {

        String email = SecurityContextHolder
                .getContext()
                .getAuthentication().getName();

        return userRepository.findByEmail(email);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public TaskResponseDto createTask(
            String projectId,
            TaskRequestDto request) {

        User currentUser = getCurrentUser();

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Project not found"));
        projectService.checkProjectAccess(project, currentUser);

        Task task = new Task();

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setPriority(
                request.getPriority() == null
                        ? TaskPriority.MEDIUM
                        : request.getPriority()
        );
        task.setDueDate(request.getDueDate());
        task.setCreatedBy(currentUser);
        task.setProject(project);

        if (request.getAssignedUserId() != null) {

            User developer = userRepository
                    .findById(request.getAssignedUserId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("User not found"));

            projectService.checkDeveloperMembership(
                    project,
                    developer
            );

            task.setAssignedUser(developer);
        }

        Task savedTask = taskRepository.save(task);
        validateDateRange(task.getCreatedAt().toLocalDate(), request.getDueDate());

        return mapToResponse(savedTask);
    }

    private void checkTaskAccess(Task task, User user) {

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        if (user.getRole() == UserRole.MANAGER &&
                task.getProject().getOwner().getId()
                        .equals(user.getId())) {
            return;
        }

        if (user.getRole() == UserRole.DEVELOPER &&
                task.getAssignedUser() != null &&
                task.getAssignedUser().getId()
                        .equals(user.getId())) {
            return;
        }

        throw new AccessDeniedException(
                "You don't have permission to access this task"
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public TaskResponseDto updateTask(
            String taskId,
            TaskUpdateRequestDto request) {

        User currentUser = getCurrentUser();

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Task not found"));

        projectService.checkProjectAccess(
                task.getProject(),
                currentUser
        );

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus());
        task.setPriority(request.getPriority());
        task.setDueDate(request.getDueDate());

        if (request.getAssignedUserId() != null) {

            User developer = userRepository
                    .findById(request.getAssignedUserId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("User not found"));

            projectService.checkDeveloperMembership(
                    task.getProject(),
                    developer
            );

            task.setAssignedUser(developer);
        }

        validateDateRange(
                task.getCreatedAt().toLocalDate(),
                request.getDueDate()
        );

        Task updatedTask = taskRepository.save(task);

        return mapToResponse(updatedTask);
    }


    @PreAuthorize("hasRole('DEVELOPER')")
    public TaskResponseDto updateTaskStatus(
            String taskId,
            TaskStatus newStatus) {

        User currentUser = getCurrentUser();

        // Only developers can use this endpoint.
        if (currentUser.getRole() != UserRole.DEVELOPER) {
            throw new AccessDeniedException(
                    "Only developers can update task status"
            );
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Task not found"));

        // Developer must be assigned to this task.
        if (task.getAssignedUser() == null ||
                !task.getAssignedUser().getId()
                        .equals(currentUser.getId())) {

            throw new AccessDeniedException(
                    "You can only update the status of tasks assigned to you"
            );
        }

        if (newStatus == null) {
            throw new IllegalArgumentException(
                    "Task status cannot be null"
            );
        }

        task.setStatus(newStatus);

        Task updatedTask = taskRepository.save(task);

        return mapToResponse(updatedTask);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public TaskResponseDto assignTask(
            String taskId,
            String developerId) {

        User currentUser = getCurrentUser();

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Task not found"));

        projectService.checkProjectAccess(task.getProject(), currentUser);

        User developer = userRepository.findById(developerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        projectService.checkDeveloperMembership(
                task.getProject(),
                developer
        );

        // Verify developer is a member of the task's project.
        task.setAssignedUser(developer);
        Task assignedTask = taskRepository.save(task);
        return mapToResponse(assignedTask);
    }

    public List<TaskResponseDto> getMyTasks() {

        User currentUser = getCurrentUser();

        List<Task> tasks;

        switch (currentUser.getRole()) {

            case ADMIN:
                tasks = taskRepository.findAll();
                break;

            case MANAGER:
                tasks = taskRepository.findByProject_Owner_Id(
                        currentUser.getId());
                break;

            case DEVELOPER:
                tasks = taskRepository.findByAssignedUser_Id(
                        currentUser.getId());
                break;

            default:
                throw new AccessDeniedException("Access denied");
        }

        return tasks.stream()
                .map(this::mapToResponse)
                .toList();
    }

    public TaskResponseDto getTaskById(String taskId) {

        User currentUser = getCurrentUser();

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Task not found"));

        checkTaskAccess(task, currentUser);

        return mapToResponse(task);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void deleteTask(String taskId) {

        User currentUser = getCurrentUser();

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Task not found"));

        projectService.checkProjectAccess(
                task.getProject(),
                currentUser
        );

        taskRepository.delete(task);
    }

    private TaskResponseDto mapToResponse(Task task) {

        TaskResponseDto response = new TaskResponseDto();

        response.setId(task.getId());
        response.setTitle(task.getTitle());
        response.setDescription(task.getDescription());
        response.setStatus(task.getStatus());
        response.setPriority(task.getPriority());
        response.setDueDate(task.getDueDate());
        response.setCreatedAt(task.getCreatedAt());
        response.setUpdatedAt(task.getUpdatedAt());

        response.setProjectId(task.getProject().getId());
        response.setProjectName(task.getProject().getName());

        if (task.getAssignedUser() != null) {
            response.setAssignedUserId(
                    task.getAssignedUser().getId());

            response.setAssignedUserName(
                    task.getAssignedUser().getName());
        }

        if (task.getCreatedBy() != null) {

            response.setCreatedById(
                    task.getCreatedBy().getId()
            );

            response.setCreatedByName(
                    task.getCreatedBy().getName()
            );
        }

        return response;
    }

    private void validateDateRange(
            LocalDate createdDate,
            LocalDate dueDate) {

        if (createdDate != null
                && dueDate != null
                && dueDate.isBefore(createdDate)) {

            throw new DateMismatchException(
                    "Due date cannot be before created date");
        }
    }
}
