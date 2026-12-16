package com.devtrack.repository;

import com.devtrack.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, String> {
    List<Notification> findByRecipient_IdOrderByCreatedAtDesc(String recipientId);
    Optional<Notification> findByIdAndRecipient_Id(String notificationId, String recipientId);
}
