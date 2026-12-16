package com.devtrack.service;

import com.devtrack.entity.Notification;
import com.devtrack.entity.Project;
import com.devtrack.entity.Task;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.NotificationRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {
    @Mock private NotificationRepository notificationRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private NotificationService notificationService;

    private User user(String id, String email, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName(role.name());
        user.setEmail(email);
        user.setRole(role);
        return user;
    }

    private void authenticate(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getEmail(), "credentials"));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(user);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listsOnlyCurrentUsersNotificationsInRepositoryNewestFirstOrder() {
        User recipient = user("user-1", "user@example.com", UserRole.DEVELOPER);
        authenticate(recipient);
        Notification newest = new Notification();
        newest.setId("n-2");
        newest.setRecipient(recipient);
        newest.setMessage("New");
        newest.setType("TASK_ASSIGNED");
        newest.setCreatedAt(LocalDateTime.of(2026, 12, 16, 11, 0));
        Notification older = new Notification();
        older.setId("n-1");
        older.setRecipient(recipient);
        older.setMessage("Old");
        older.setType("COMMENT_ADDED");
        older.setCreatedAt(LocalDateTime.of(2026, 12, 16, 10, 0));
        when(notificationRepository.findByRecipient_IdOrderByCreatedAtDesc("user-1"))
                .thenReturn(List.of(newest, older));

        var result = notificationService.listMyNotifications();

        assertEquals(List.of("n-2", "n-1"), result.stream().map(x -> x.id()).toList());
        verify(notificationRepository).findByRecipient_IdOrderByCreatedAtDesc("user-1");
    }

    @Test
    void marksOwnedNotificationAsReadAndPersistsReadTimestamp() {
        User recipient = user("user-1", "user@example.com", UserRole.DEVELOPER);
        authenticate(recipient);
        Notification notification = new Notification();
        notification.setId("n-1");
        notification.setRecipient(recipient);
        notification.setMessage("Assigned");
        notification.setType("TASK_ASSIGNED");
        when(notificationRepository.findById("n-1")).thenReturn(Optional.of(notification));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = notificationService.markAsRead("n-1");

        assertTrue(result.read());
        assertNotNull(result.readAt());
        verify(notificationRepository).save(notification);
    }

    @Test
    void deniesMarkingAnotherUsersNotificationAsRead() {
        User current = user("user-1", "user@example.com", UserRole.DEVELOPER);
        User other = user("user-2", "other@example.com", UserRole.DEVELOPER);
        authenticate(current);
        Notification notification = new Notification();
        notification.setId("n-1");
        notification.setRecipient(other);
        when(notificationRepository.findById("n-1")).thenReturn(Optional.of(notification));

        assertThrows(AccessDeniedException.class, () -> notificationService.markAsRead("n-1"));
        verify(notificationRepository, never()).save(any(Notification.class));
    }

    @Test
    void throwsNotFoundForMissingNotification() {
        User recipient = user("user-1", "user@example.com", UserRole.DEVELOPER);
        authenticate(recipient);
        when(notificationRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> notificationService.markAsRead("missing"));
        verify(notificationRepository, never()).save(any(Notification.class));
    }

    @Test
    void assignmentCreatesRecipientNotification() {
        User recipient = user("user-1", "user@example.com", UserRole.DEVELOPER);
        Task task = new Task();
        task.setId("task-1");
        task.setTitle("Implement notifications");
        notificationService.notifyAssignment(task, recipient);

        verify(notificationRepository).save(argThat(n ->
                n.getRecipient().equals(recipient)
                        && "TASK_ASSIGNED".equals(n.getType())
                        && n.getRelatedResourceId().equals("task-1")
                        && !n.isRead()));
    }

    @Test
    void commentNotifiesAssigneeAndCreatorButNotCommentAuthor() {
        User author = user("author", "author@example.com", UserRole.DEVELOPER);
        User assignee = user("assignee", "assignee@example.com", UserRole.DEVELOPER);
        User creator = user("creator", "creator@example.com", UserRole.MANAGER);
        Task task = new Task();
        task.setId("task-1");
        task.setTitle("Implement notifications");
        task.setAssignedUser(assignee);
        task.setCreatedBy(creator);

        notificationService.notifyComment(task, author);

        verify(notificationRepository, times(2)).save(any(Notification.class));
        verify(notificationRepository).save(argThat(n -> n.getRecipient().equals(assignee)
                && "COMMENT_ADDED".equals(n.getType())));
        verify(notificationRepository).save(argThat(n -> n.getRecipient().equals(creator)
                && "COMMENT_ADDED".equals(n.getType())));
    }
}
