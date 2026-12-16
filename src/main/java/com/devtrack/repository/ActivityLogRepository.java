package com.devtrack.repository;

import com.devtrack.entity.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, String> {
    List<ActivityLog> findByTask_IdOrderByCreatedAtAsc(String taskId);
}
