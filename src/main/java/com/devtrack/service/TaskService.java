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
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.DateMismatchException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.entity.ActivityLog;
import com.devtrack.repository.ActivityLogRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.TaskRepository;
import com.devtrack.repository.UserRepository;
import com.devtrack.specification.TaskSpecification;
import jakarta.persistence.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
public class TaskService {
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectService projectService;
    private final ActivityLogRepository activityLogRepository;
    private final NotificationService notificationService;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository, UserRepository userRepository, ProjectService projectService, ActivityLogRepository activityLogRepository, NotificationService notificationService) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectService = projectService;
        this.activityLogRepository = activityLogRepository;
        this.notificationService = notificationService;
    }


    private User getCurrentUser() {

        String email = SecurityContextHolder
                .getContext()
                .getAuthentication().getName();

        return userRepository.findByEmail(email);
    }

    @Transactional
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

        validateDateRange(LocalDate.now(), request.getDueDate());
        Task savedTask = taskRepository.save(task);
        recordActivity(savedTask, currentUser, "TASK_CREATED", "Task created");
        if (savedTask.getAssignedUser() != null) {
            recordActivity(savedTask, currentUser, "TASK_ASSIGNED",
                    "Task assigned to " + savedTask.getAssignedUser().getName());
            notificationService.notifyAssignment(savedTask, savedTask.getAssignedUser());
        }

        return mapToResponse(savedTask);
    }

    public void checkTaskAccess(Task task, User user) {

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

    @Transactional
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

        TaskStatus previousStatus = task.getStatus();
        String previousAssigneeId = task.getAssignedUser() == null ? null : task.getAssignedUser().getId();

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
        if (previousStatus != updatedTask.getStatus()) {
            recordActivity(updatedTask, currentUser, "STATUS_CHANGED",
                    "Status changed from " + previousStatus + " to " + updatedTask.getStatus());
        }
        String updatedAssigneeId = updatedTask.getAssignedUser() == null ? null : updatedTask.getAssignedUser().getId();
        if (!java.util.Objects.equals(previousAssigneeId, updatedAssigneeId) && updatedTask.getAssignedUser() != null) {
            recordActivity(updatedTask, currentUser, "TASK_ASSIGNED",
                    "Task assigned to " + updatedTask.getAssignedUser().getName());
            notificationService.notifyAssignment(updatedTask, updatedTask.getAssignedUser());
        }

        return mapToResponse(updatedTask);
    }


    @Transactional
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

        TaskStatus previousStatus = task.getStatus();
        task.setStatus(newStatus);

        Task updatedTask = taskRepository.save(task);
        if (previousStatus != newStatus) {
            recordActivity(updatedTask, currentUser, "STATUS_CHANGED",
                    "Status changed from " + previousStatus + " to " + newStatus);
        }

        return mapToResponse(updatedTask);
    }

    @Transactional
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
        String previousAssigneeId = task.getAssignedUser() == null ? null : task.getAssignedUser().getId();
        task.setAssignedUser(developer);
        Task assignedTask = taskRepository.save(task);
        if (!java.util.Objects.equals(previousAssigneeId, developer.getId())) {
            recordActivity(assignedTask, currentUser, "TASK_ASSIGNED",
                    "Task assigned to " + developer.getName());
            notificationService.notifyAssignment(assignedTask, developer);
        }
        return mapToResponse(assignedTask);
    }


    public Page<TaskResponseDto> searchTasks(
            String projectId,
            TaskStatus status,
            TaskPriority priority,
            String assigneeId,
            String title,
            int page,
            int size,
            String sortBy,
            String direction) {

        User currentUser = getCurrentUser();

        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page index cannot be negative"
            );
        }

        if (size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and 100"
            );
        }

        if (!"dueDate".equals(sortBy) && !"createdAt".equals(sortBy)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported sort field. Allowed fields: dueDate, createdAt"
            );
        }

        if (!"ASC".equalsIgnoreCase(direction)
                && !"DESC".equalsIgnoreCase(direction)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sort direction must be ASC or DESC"
            );
        }

        Sort.Direction sortDirection = Sort.Direction.fromString(direction);
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, sortBy)
        );

        Specification<Task> specification = Specification.allOf(List.of(
                TaskSpecification.hasProjectId(projectId),
                TaskSpecification.hasStatus(status),
                TaskSpecification.hasPriority(priority),
                TaskSpecification.hasAssigneeId(assigneeId),
                TaskSpecification.titleContains(title)
        ));

        switch (currentUser.getRole()) {
            case ADMIN -> {
                // Administrators can search across all tasks.
            }
            case MANAGER -> specification = specification.and(
                    TaskSpecification.ownedByManager(currentUser.getId())
            );
            case DEVELOPER -> specification = specification.and(
                    TaskSpecification.assignedToDeveloper(currentUser.getId())
            );
            default -> throw new AccessDeniedException("Access denied");
        }

        return taskRepository.findAll(specification, pageable)
                .map(this::mapToResponse);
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

    @Transactional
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

    private void recordActivity(Task task, User actor, String action, String description) {
        ActivityLog activity = new ActivityLog();
        activity.setTask(task);
        activity.setActor(actor);
        activity.setAction(action);
        activity.setDescription(description);
        activityLogRepository.save(activity);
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
