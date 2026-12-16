package com.devtrack.controller;

import com.devtrack.dto.TaskResponseDto;
import com.devtrack.dto.CommentResponseDto;
import com.devtrack.dto.ActivityLogResponseDto;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import com.devtrack.exception.GlobalExceptionHandler;
import com.devtrack.service.TaskService;
import com.devtrack.service.TaskCommentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TaskControllerTest {

    private TaskService taskService;
    private TaskCommentService taskCommentService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        taskService = mock(TaskService.class);
        taskCommentService = mock(TaskCommentService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mvc = MockMvcBuilders.standaloneSetup(new TaskController(taskService, taskCommentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    private TaskResponseDto response() {
        return new TaskResponseDto(
                "task-1",
                "Implement JWT",
                "Token authentication",
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                LocalDate.of(2027, 1, 15),
                null,
                null,
                "project-1",
                "DevTrack",
                "developer-1",
                "DEVELOPER",
                "manager-1",
                "Manager"
        );
    }

    @Test
    void createsTaskAndReturns201() throws Exception {
        when(taskService.createTask(eq("project-1"), any())).thenReturn(response());

        mvc.perform(post("/api/projects/project-1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Implement JWT","description":"Token authentication","priority":"HIGH","dueDate":"15-01-2027","assignedUserId":"developer-1"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("task-1"))
                .andExpect(jsonPath("$.title").value("Implement JWT"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.projectId").value("project-1"))
                .andExpect(jsonPath("$.assignedUserId").value("developer-1"));

        verify(taskService).createTask(eq("project-1"), any());
    }

    @Test
    void rejectsBlankTaskTitleBeforeCallingService() throws Exception {
        mvc.perform(post("/api/projects/project-1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":" ","description":"Invalid task"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").exists());

        verifyNoInteractions(taskService);
    }

    @Test
    void searchesTasksWithDefaultPagination() throws Exception {

        Page<TaskResponseDto> result = new PageImpl<>(
                List.of(response()),
                PageRequest.of(0, 10),
                1
        );

        when(taskService.searchTasks(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(0),
                eq(10),
                eq("createdAt"),
                eq("DESC")
        )).thenReturn(result);

        mvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("task-1"))
                .andExpect(jsonPath("$.content[0].title").value("Implement JWT"))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(taskService).searchTasks(
                null,
                null,
                null,
                null,
                null,
                0,
                10,
                "createdAt",
                "DESC"
        );
    }

    @Test
    void passesCombinedFiltersAndPaginationToService() throws Exception {
        Page<TaskResponseDto> result = new PageImpl<>(
                List.of(response()), PageRequest.of(1, 5), 6);
        when(taskService.searchTasks(
                eq("project-1"), eq(TaskStatus.TODO), eq(TaskPriority.HIGH),
                eq("developer-1"), eq("JWT"), eq(1), eq(5),
                eq("dueDate"), eq("ASC")
        )).thenReturn(result);

        mvc.perform(get("/api/tasks")
                        .param("projectId", "project-1")
                        .param("status", "TODO")
                        .param("priority", "HIGH")
                        .param("assigneeId", "developer-1")
                        .param("title", "JWT")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sortBy", "dueDate")
                        .param("direction", "ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(6));

        verify(taskService).searchTasks(
                "project-1", TaskStatus.TODO, TaskPriority.HIGH,
                "developer-1", "JWT", 1, 5, "dueDate", "ASC");
    }

    @Test
    void rejectsInvalidStatusBeforeCallingService() throws Exception {
        mvc.perform(get("/api/tasks").param("status", "INVALID"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(taskService);
    }

    @Test
    void updatesTaskAndReturnsUpdatedRepresentation() throws Exception {
        when(taskService.updateTask(eq("task-1"), any())).thenReturn(response());

        mvc.perform(put("/api/tasks/task-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Implement JWT","description":"Token authentication","status":"IN_PROGRESS","priority":"HIGH","dueDate":"15-01-2027"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.priority").value("HIGH"));

        verify(taskService).updateTask(eq("task-1"), any());
    }

    @Test
    void rejectsBlankTitleWhenUpdatingTask() throws Exception {
        mvc.perform(put("/api/tasks/task-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").exists());

        verifyNoInteractions(taskService);
    }

    @Test
    void assignsTaskToDeveloper() throws Exception {
        when(taskService.assignTask("task-1", "developer-1")).thenReturn(response());

        mvc.perform(patch("/api/tasks/task-1/assignee/developer-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedUserId").value("developer-1"));

        verify(taskService).assignTask("task-1", "developer-1");
    }

    @Test
    void rejectsInvalidTaskStatusParameterWithBadRequest() throws Exception {
        mvc.perform(patch("/api/tasks/task-1/status")
                        .param("status", "NOT_A_VALID_STATUS"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(taskService);
    }
    @Test
    void getsTaskById() throws Exception {

        when(taskService.getTaskById("task-1"))
                .thenReturn(response());

        mvc.perform(get("/api/tasks/task-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("task-1"))
                .andExpect(jsonPath("$.title").value("Implement JWT"));

        verify(taskService).getTaskById("task-1");
    }
    @Test
    void deletesTaskAndReturns204() throws Exception {

        doNothing().when(taskService).deleteTask("task-1");

        mvc.perform(delete("/api/tasks/task-1"))
                .andExpect(status().isNoContent());

        verify(taskService).deleteTask("task-1");
    }
    @Test
    void updatesTaskStatus() throws Exception {

        when(taskService.updateTaskStatus(
                "task-1",
                TaskStatus.DONE
        )).thenReturn(response());

        mvc.perform(patch("/api/tasks/task-1/status")
                        .param("status", "DONE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("task-1"));

        verify(taskService).updateTaskStatus(
                "task-1",
                TaskStatus.DONE
        );
    }
    @Test
    void addsCommentAndReturns201WithAuthorAndTimestamp() throws Exception {
        when(taskCommentService.addComment(eq("task-1"), any()))
                .thenReturn(new CommentResponseDto(
                        "comment-1", "task-1", "developer-1", "Developer",
                        "Looks good", java.time.LocalDateTime.of(2026, 12, 16, 10, 0)));

        mvc.perform(post("/api/tasks/task-1/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"Looks good"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("comment-1"))
                .andExpect(jsonPath("$.authorId").value("developer-1"))
                .andExpect(jsonPath("$.authorName").value("Developer"))
                .andExpect(jsonPath("$.content").value("Looks good"))
                .andExpect(jsonPath("$.createdAt").exists());

        verify(taskCommentService).addComment(eq("task-1"), any());
    }

    @Test
    void rejectsBlankCommentBeforeCallingService() throws Exception {
        mvc.perform(post("/api/tasks/task-1/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.content").exists());

        verifyNoInteractions(taskCommentService);
    }

    @Test
    void listsTaskComments() throws Exception {
        when(taskCommentService.listComments("task-1")).thenReturn(List.of(
                new CommentResponseDto("comment-1", "task-1", "developer-1",
                        "Developer", "First", java.time.LocalDateTime.of(2026, 12, 16, 9, 0))));

        mvc.perform(get("/api/tasks/task-1/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("First"))
                .andExpect(jsonPath("$[0].authorName").value("Developer"));

        verify(taskCommentService).listComments("task-1");
    }

    @Test
    void listsTaskActivity() throws Exception {
        when(taskCommentService.listActivity("task-1")).thenReturn(List.of(
                new ActivityLogResponseDto("activity-1", "task-1", "manager-1",
                        "Manager", "STATUS_CHANGED", "Status changed from TODO to DONE",
                        java.time.LocalDateTime.of(2026, 12, 16, 10, 0))));

        mvc.perform(get("/api/tasks/task-1/activity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("STATUS_CHANGED"))
                .andExpect(jsonPath("$[0].actorName").value("Manager"))
                .andExpect(jsonPath("$[0].createdAt").exists());

        verify(taskCommentService).listActivity("task-1");
    }

}
