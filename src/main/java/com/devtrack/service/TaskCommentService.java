package com.devtrack.service;

import com.devtrack.dto.ActivityLogResponseDto;
import com.devtrack.dto.CommentRequestDto;
import com.devtrack.dto.CommentResponseDto;
import com.devtrack.entity.ActivityLog;
import com.devtrack.entity.Comment;
import com.devtrack.entity.Task;
import com.devtrack.entity.User;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.ActivityLogRepository;
import com.devtrack.repository.CommentRepository;
import com.devtrack.repository.TaskRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskCommentService {
    private final TaskRepository taskRepository;
    private final CommentRepository commentRepository;
    private final ActivityLogRepository activityLogRepository;
    private final ProjectService projectService;
    private final TaskService taskService;
    private final NotificationService notificationService;

    public TaskCommentService(TaskRepository taskRepository,
                              CommentRepository commentRepository,
                              ActivityLogRepository activityLogRepository,
                              ProjectService projectService,
                              TaskService taskService,
                              NotificationService notificationService) {
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.activityLogRepository = activityLogRepository;
        this.projectService = projectService;
        this.taskService = taskService;
        this.notificationService = notificationService;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public CommentResponseDto addComment(String taskId, CommentRequestDto request) {
        User author = projectService.getCurrentUser();
        Task task = findTask(taskId);
        taskService.checkTaskAccess(task, author);

        Comment comment = new Comment();
        comment.setTask(task);
        comment.setAuthor(author);
        comment.setContent(request.content().trim());
        Comment savedComment = commentRepository.save(comment);

        ActivityLog activity = new ActivityLog();
        activity.setTask(task);
        activity.setActor(author);
        activity.setAction("COMMENT_ADDED");
        activity.setDescription(author.getName() + " added a comment");
        activityLogRepository.save(activity);
        notificationService.notifyComment(task, author);

        return toCommentResponse(savedComment);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public List<CommentResponseDto> listComments(String taskId) {
        User currentUser = projectService.getCurrentUser();
        Task task = findTask(taskId);
        taskService.checkTaskAccess(task, currentUser);
        return commentRepository.findByTask_IdOrderByCreatedAtAsc(taskId)
                .stream().map(this::toCommentResponse).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public List<ActivityLogResponseDto> listActivity(String taskId) {
        User currentUser = projectService.getCurrentUser();
        Task task = findTask(taskId);
        taskService.checkTaskAccess(task, currentUser);
        return activityLogRepository.findByTask_IdOrderByCreatedAtAsc(taskId)
                .stream().map(this::toActivityResponse).toList();
    }

    private Task findTask(String taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
    }

    private CommentResponseDto toCommentResponse(Comment comment) {
        return new CommentResponseDto(
                comment.getId(),
                comment.getTask().getId(),
                comment.getAuthor().getId(),
                comment.getAuthor().getName(),
                comment.getContent(),
                comment.getCreatedAt()
        );
    }

    private ActivityLogResponseDto toActivityResponse(ActivityLog activity) {
        return new ActivityLogResponseDto(
                activity.getId(),
                activity.getTask().getId(),
                activity.getActor().getId(),
                activity.getActor().getName(),
                activity.getAction(),
                activity.getDescription(),
                activity.getCreatedAt()
        );
    }
}
