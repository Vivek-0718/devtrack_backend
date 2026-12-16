package com.devtrack.controller;

import com.devtrack.dto.TaskRequestDto;
import com.devtrack.dto.TaskResponseDto;
import com.devtrack.dto.TaskUpdateRequestDto;
import com.devtrack.dto.CommentRequestDto;
import com.devtrack.dto.CommentResponseDto;
import com.devtrack.dto.ActivityLogResponseDto;
import com.devtrack.enums.TaskStatus;
import com.devtrack.enums.TaskPriority;
import org.springframework.data.domain.Page;
import com.devtrack.service.TaskService;
import com.devtrack.service.TaskCommentService;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;



@RestController
@RequestMapping("/api")
public class TaskController {

    private final TaskService taskService;
    private final TaskCommentService taskCommentService;

    public TaskController(TaskService taskService, TaskCommentService taskCommentService) {
        this.taskService = taskService;
        this.taskCommentService = taskCommentService;
    }

    @PostMapping("/projects/{projectId}/tasks")
    public ResponseEntity<TaskResponseDto> createTask(
            @PathVariable String projectId,
            @Valid @RequestBody TaskRequestDto request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.createTask(projectId, request));
    }

    @GetMapping("/tasks")
    public ResponseEntity<Page<TaskResponseDto>> searchTasks(
            @RequestParam(required = false) String projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) String assigneeId,
            @RequestParam(required = false) String title,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {

        return ResponseEntity.ok(taskService.searchTasks(
                projectId, status, priority, assigneeId, title,
                page, size, sortBy, direction
        ));
    }

    @PutMapping("/tasks/{taskId}")
    public ResponseEntity<TaskResponseDto> updateTask(
            @PathVariable String taskId,
            @Valid @RequestBody TaskUpdateRequestDto request) {

        return ResponseEntity.ok(
                taskService.updateTask(taskId, request));
    }

    @PatchMapping("/tasks/{taskId}/assignee/{userId}")
    public ResponseEntity<TaskResponseDto> assignTask(
            @PathVariable String taskId,
            @PathVariable String userId) {

        return ResponseEntity.ok(
                taskService.assignTask(taskId, userId));
    }

    @GetMapping("/tasks/{taskId}")
    public ResponseEntity<TaskResponseDto> getTaskById(
            @PathVariable String taskId) {

        return ResponseEntity.ok(
                taskService.getTaskById(taskId)
        );
    }

    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable String taskId) {

        taskService.deleteTask(taskId);

        return ResponseEntity.noContent().build();
    }


    @PatchMapping("/tasks/{taskId}/status")
    public ResponseEntity<TaskResponseDto> updateTaskStatus(
            @PathVariable String taskId,
            @RequestParam TaskStatus status) {

        return ResponseEntity.ok(
                taskService.updateTaskStatus(taskId, status)
        );
    }

    @PostMapping("/tasks/{taskId}/comments")
    public ResponseEntity<CommentResponseDto> addComment(
            @PathVariable String taskId,
            @Valid @RequestBody CommentRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskCommentService.addComment(taskId, request));
    }

    @GetMapping("/tasks/{taskId}/comments")
    public ResponseEntity<List<CommentResponseDto>> listComments(@PathVariable String taskId) {
        return ResponseEntity.ok(taskCommentService.listComments(taskId));
    }

    @GetMapping("/tasks/{taskId}/activity")
    public ResponseEntity<List<ActivityLogResponseDto>> listActivity(@PathVariable String taskId) {
        return ResponseEntity.ok(taskCommentService.listActivity(taskId));
    }
}
