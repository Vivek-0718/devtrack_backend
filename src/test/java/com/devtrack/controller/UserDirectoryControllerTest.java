package com.devtrack.controller;

import com.devtrack.dto.UserResponseDto;
import com.devtrack.enums.UserRole;
import com.devtrack.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class UserDirectoryControllerTest {
    private UserService userService;
    private UserDirectoryController controller;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        controller = new UserDirectoryController(userService);
    }

    @Test
    void forwardsSearchAndReturnsDeveloperDirectory() {
        List<UserResponseDto> developers = List.of(new UserResponseDto(
                "developer-1", "Jane", "jane@example.com", UserRole.DEVELOPER,
                LocalDateTime.of(2026, 12, 1, 10, 0)));
        when(userService.searchDevelopers("jane")).thenReturn(developers);

        ResponseEntity<List<UserResponseDto>> response = controller.searchDevelopers("jane");

        assertEquals(200, response.getStatusCode().value());
        assertEquals(developers, response.getBody());
        verify(userService).searchDevelopers("jane");
    }
}
