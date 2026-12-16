package com.devtrack.service;

import com.devtrack.dto.CommentRequestDto;
import com.devtrack.dto.CommentResponseDto;
import com.devtrack.entity.ActivityLog;
import com.devtrack.entity.Comment;
import com.devtrack.entity.Project;
import com.devtrack.entity.Task;
import com.devtrack.entity.User;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.repository.ActivityLogRepository;
import com.devtrack.repository.CommentRepository;
import com.devtrack.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskCommentServiceTest {
    @Mock private TaskRepository taskRepository;
    @Mock private CommentRepository commentRepository;
    @Mock private ActivityLogRepository activityLogRepository;
    @Mock private ProjectService projectService;
    @Mock private TaskService taskService;
    @Mock private NotificationService notificationService;
    @InjectMocks private TaskCommentService taskCommentService;

    private User user(String id, String name, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setEmail(name.toLowerCase() + "@example.com");
        user.setRole(role);
        return user;
    }

    private Task task(User manager, User assignee) {
        Project project = new Project();
        project.setId("project-1");
        project.setName("DevTrack");
        project.setOwner(manager);
        Task task = new Task();
        task.setId("task-1");
        task.setTitle("Add comments");
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.MEDIUM);
        task.setProject(project);
        task.setAssignedUser(assignee);
        return task;
    }

    @Test
    void createsCommentUsingAuthenticatedAuthorAndRecordsActivity() {
        User developer = user("developer-1", "Developer", UserRole.DEVELOPER);
        User manager = user("manager-1", "Manager", UserRole.MANAGER);
        Task task = task(manager, developer);
        when(projectService.getCurrentUser()).thenReturn(developer);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(commentRepository.save(any(Comment.class))).thenAnswer(invocation -> {
            Comment saved = invocation.getArgument(0);
            saved.setId("comment-1");
            saved.setCreatedAt(LocalDateTime.of(2026, 12, 16, 10, 0));
            return saved;
        });

        CommentResponseDto response = taskCommentService.addComment(
                "task-1", new CommentRequestDto("  Looks good  "));

        assertEquals("comment-1", response.id());
        assertEquals("task-1", response.taskId());
        assertEquals("developer-1", response.authorId());
        assertEquals("Developer", response.authorName());
        assertEquals("Looks good", response.content());
        assertNotNull(response.createdAt());
        verify(taskService).checkTaskAccess(task, developer);
        verify(activityLogRepository).save(argThat(log ->
                "COMMENT_ADDED".equals(log.getAction())
                        && log.getActor().equals(developer)
                        && log.getTask().equals(task)));
        verify(notificationService).notifyComment(task, developer);
    }

    @Test
    void deniesCommentWhenUserDoesNotHaveTaskAccess() {
        User otherDeveloper = user("developer-2", "Other", UserRole.DEVELOPER);
        User manager = user("manager-1", "Manager", UserRole.MANAGER);
        Task task = task(manager, user("developer-1", "Assigned", UserRole.DEVELOPER));
        when(projectService.getCurrentUser()).thenReturn(otherDeveloper);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        doThrow(new AccessDeniedException("You don't have permission to access this task"))
                .when(taskService).checkTaskAccess(task, otherDeveloper);

        assertThrows(AccessDeniedException.class, () ->
                taskCommentService.addComment("task-1", new CommentRequestDto("not allowed")));

        verifyNoInteractions(commentRepository, activityLogRepository, notificationService);
    }

    @Test
    void listsCommentsInRepositoryChronologicalOrder() {
        User developer = user("developer-1", "Developer", UserRole.DEVELOPER);
        User manager = user("manager-1", "Manager", UserRole.MANAGER);
        Task task = task(manager, developer);
        Comment first = new Comment();
        first.setId("comment-1");
        first.setTask(task);
        first.setAuthor(developer);
        first.setContent("First");
        first.setCreatedAt(LocalDateTime.of(2026, 12, 16, 9, 0));
        Comment second = new Comment();
        second.setId("comment-2");
        second.setTask(task);
        second.setAuthor(manager);
        second.setContent("Second");
        second.setCreatedAt(LocalDateTime.of(2026, 12, 16, 10, 0));
        when(projectService.getCurrentUser()).thenReturn(developer);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(commentRepository.findByTask_IdOrderByCreatedAtAsc("task-1"))
                .thenReturn(List.of(first, second));

        List<CommentResponseDto> result = taskCommentService.listComments("task-1");

        assertEquals(List.of("First", "Second"),
                result.stream().map(CommentResponseDto::content).toList());
        verify(commentRepository).findByTask_IdOrderByCreatedAtAsc("task-1");
    }

    @Test
    void listsActivityChronologicallyForTaskWithAccess() {
        User developer = user("developer-1", "Developer", UserRole.DEVELOPER);
        User manager = user("manager-1", "Manager", UserRole.MANAGER);
        Task task = task(manager, developer);
        ActivityLog log = new ActivityLog();
        log.setId("activity-1");
        log.setTask(task);
        log.setActor(manager);
        log.setAction("STATUS_CHANGED");
        log.setDescription("Status changed from TODO to IN_PROGRESS");
        log.setCreatedAt(LocalDateTime.of(2026, 12, 16, 10, 0));
        when(projectService.getCurrentUser()).thenReturn(developer);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(activityLogRepository.findByTask_IdOrderByCreatedAtAsc("task-1"))
                .thenReturn(List.of(log));

        var result = taskCommentService.listActivity("task-1");

        assertEquals(1, result.size());
        assertEquals("STATUS_CHANGED", result.get(0).action());
        assertEquals("Manager", result.get(0).actorName());
        assertNotNull(result.get(0).createdAt());
    }
}
