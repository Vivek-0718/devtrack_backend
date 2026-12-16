package com.devtrack.controller;

import com.devtrack.dto.TaskRequestDto;
import com.devtrack.dto.TaskResponseDto;
import com.devtrack.dto.TaskUpdateRequestDto;
import com.devtrack.enums.TaskStatus;
import com.devtrack.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping("/projects/{projectId}/tasks")
    public ResponseEntity<TaskResponseDto> createTask(
            @PathVariable String projectId,
            @Valid @RequestBody TaskRequestDto request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.createTask(projectId, request));
    }

    @GetMapping("/tasks")
    public ResponseEntity<List<TaskResponseDto>> getMyTasks() {

        return ResponseEntity.ok(taskService.getMyTasks());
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

}
