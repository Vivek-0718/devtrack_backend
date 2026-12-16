package com.devtrack.controller;

import com.devtrack.dto.NotificationResponseDto;
import com.devtrack.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationControllerTest {
    private NotificationService notificationService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        notificationService = mock(NotificationService.class);
        mvc = MockMvcBuilders.standaloneSetup(new NotificationController(notificationService)).build();
    }

    @Test
    void listsCurrentUsersNotifications() throws Exception {
        when(notificationService.listMyNotifications()).thenReturn(List.of(
                new NotificationResponseDto("n-1", "Assigned to task", "TASK_ASSIGNED",
                        "task-1", false, LocalDateTime.of(2026, 12, 16, 10, 0), null)));

        mvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("n-1"))
                .andExpect(jsonPath("$[0].read").value(false))
                .andExpect(jsonPath("$[0].type").value("TASK_ASSIGNED"));

        verify(notificationService).listMyNotifications();
    }

    @Test
    void marksNotificationAsRead() throws Exception {
        when(notificationService.markAsRead("n-1")).thenReturn(
                new NotificationResponseDto("n-1", "Assigned to task", "TASK_ASSIGNED",
                        "task-1", true, LocalDateTime.of(2026, 12, 16, 10, 0),
                        LocalDateTime.of(2026, 12, 16, 11, 0)));

        mvc.perform(patch("/api/notifications/n-1/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("n-1"))
                .andExpect(jsonPath("$.read").value(true))
                .andExpect(jsonPath("$.readAt").exists());

        verify(notificationService).markAsRead("n-1");
    }
}
