package com.devtrack.service;

import com.devtrack.dto.NotificationResponseDto;
import com.devtrack.entity.Notification;
import com.devtrack.entity.Task;
import com.devtrack.entity.User;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.NotificationRepository;
import com.devtrack.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    private User currentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public List<NotificationResponseDto> listMyNotifications() {
        User recipient = currentUser();
        return notificationRepository.findByRecipient_IdOrderByCreatedAtDesc(recipient.getId())
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public NotificationResponseDto markAsRead(String notificationId) {
        User recipient = currentUser();
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!notification.getRecipient().getId().equals(recipient.getId())) {
            throw new AccessDeniedException("You can only update your own notifications");
        }
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(LocalDateTime.now());
        }
        return toResponse(notificationRepository.save(notification));
    }

    @Transactional
    public void notifyAssignment(Task task, User recipient) {
        if (recipient == null) return;
        create(recipient, "You were assigned to task: " + task.getTitle(),
                "TASK_ASSIGNED", task.getId());
    }

    @Transactional
    public void notifyComment(Task task, User actor) {
        Map<String, User> recipients = new LinkedHashMap<>();
        User assignee = task.getAssignedUser();
        User creator = task.getCreatedBy();
        if (assignee != null && !assignee.getId().equals(actor.getId())) {
            recipients.put(assignee.getId(), assignee);
        }
        if (creator != null && !creator.getId().equals(actor.getId())) {
            recipients.put(creator.getId(), creator);
        }
        recipients.values().forEach(recipient -> create(recipient,
                actor.getName() + " commented on task: " + task.getTitle(),
                "COMMENT_ADDED", task.getId()));
    }

    private void create(User recipient, String message, String type, String resourceId) {
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setMessage(message);
        notification.setType(type);
        notification.setRelatedResourceId(resourceId);
        notification.setRead(false);
        notificationRepository.save(notification);
    }

    private NotificationResponseDto toResponse(Notification notification) {
        return new NotificationResponseDto(
                notification.getId(),
                notification.getMessage(),
                notification.getType(),
                notification.getRelatedResourceId(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getReadAt()
        );
    }
}
