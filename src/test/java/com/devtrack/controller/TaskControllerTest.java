package com.devtrack.controller;

import com.devtrack.dto.TaskResponseDto;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import com.devtrack.exception.GlobalExceptionHandler;
import com.devtrack.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TaskControllerTest {

    private TaskService taskService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        taskService = mock(TaskService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mvc = MockMvcBuilders.standaloneSetup(new TaskController(taskService))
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
    void returnsCurrentUsersTasks() throws Exception {
        when(taskService.getMyTasks()).thenReturn(List.of(response()));

        mvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("task-1"))
                .andExpect(jsonPath("$[0].title").value("Implement JWT"));

        verify(taskService).getMyTasks();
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
}
