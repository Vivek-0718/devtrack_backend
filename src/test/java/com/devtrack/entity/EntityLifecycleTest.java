package com.devtrack.entity;

import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class EntityLifecycleTest {

    @Test
    void projectPrePersistSetsCreatedAt() {
        Project project = new Project();

        assertNull(project.getCreatedAt());

        project.onCreate();

        assertNotNull(project.getCreatedAt());
    }

    @Test
    void taskPrePersistSetsTimestampsAndDefaultStatusAndPriority() {
        Task task = new Task();

        task.onCreate();

        assertNotNull(task.getCreatedAt());
        assertEquals(task.getCreatedAt(), task.getUpdatedAt());
        assertEquals(TaskStatus.TODO, task.getStatus());
        assertEquals(TaskPriority.MEDIUM, task.getPriority());
    }

    @Test
    void taskPrePersistPreservesExplicitStatusAndPriority() {
        Task task = new Task();
        task.setStatus(TaskStatus.IN_PROGRESS);
        task.setPriority(TaskPriority.HIGH);

        task.onCreate();

        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
        assertEquals(TaskPriority.HIGH, task.getPriority());
        assertNotNull(task.getCreatedAt());
    }

    @Test
    void taskPreUpdateRefreshesUpdatedAtWithoutChangingCreatedAt() {
        Task task = new Task();
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime previousUpdatedAt = LocalDateTime.of(2026, 1, 2, 10, 0);
        task.setCreatedAt(createdAt);
        task.setUpdatedAt(previousUpdatedAt);

        task.onUpdate();

        assertEquals(createdAt, task.getCreatedAt());
        assertTrue(task.getUpdatedAt().isAfter(previousUpdatedAt));
    }
}
