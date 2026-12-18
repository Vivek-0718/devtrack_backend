package com.devtrack.service;

import com.devtrack.dto.UserRequestDto;
import com.devtrack.dto.UserResponseDto;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.EmailAlreadyExistsException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.mapper.UserMapper;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private UserMapper userMapper;
    @InjectMocks private UserService userService;

    @Test
    void shouldRegisterUserSuccessfully() {
        UserRequestDto request = new UserRequestDto("John", "john@gmail.com", "password123");
        User mapped = new User();
        User saved = new User();
        UserResponseDto expected = new UserResponseDto();
        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(userMapper.toEntity(request)).thenReturn(mapped);
        when(userRepository.save(mapped)).thenReturn(saved);
        when(userMapper.toResponse(saved)).thenReturn(expected);

        UserResponseDto actual = userService.registerNewUser(request);

        assertSame(expected, actual);
        verify(userRepository).existsByEmail("john@gmail.com");
        verify(userMapper).toEntity(request);
        verify(userRepository).save(mapped);
        verify(userMapper).toResponse(saved);
    }

    @Test
    void shouldThrowWhenEmailAlreadyExists() {
        UserRequestDto request = new UserRequestDto("John", "john@gmail.com", "password123");
        when(userRepository.existsByEmail(request.getEmail())).thenReturn(true);

        EmailAlreadyExistsException exception = assertThrows(
                EmailAlreadyExistsException.class, () -> userService.registerNewUser(request));

        assertEquals("Email is already registered: john@gmail.com", exception.getMessage());
        verify(userRepository).existsByEmail("john@gmail.com");
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(userMapper);
    }

    @Test
    void returnsSafeProfileForEmail() {
        User user = new User();
        user.setId("user-1");
        user.setEmail("john@gmail.com");
        UserResponseDto response = new UserResponseDto();
        when(userRepository.findByEmail("john@gmail.com")).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);

        assertSame(response, userService.getByEmail("john@gmail.com"));
        verify(userMapper).toResponse(user);
    }

    @Test
    void throwsWhenProfileEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> userService.getByEmail("missing@example.com"));
    }

    @Test
    void searchesOnlyDeveloperAccountsAndLimitsResults() {
        User developer = new User();
        UserResponseDto response = new UserResponseDto();
        when(userRepository.searchByRole(UserRole.DEVELOPER, "jane", PageRequest.of(0, 50)))
                .thenReturn(List.of(developer));
        when(userMapper.toResponse(developer)).thenReturn(response);

        assertEquals(List.of(response), userService.searchDevelopers(" jane "));
        verify(userRepository).searchByRole(UserRole.DEVELOPER, "jane", PageRequest.of(0, 50));
    }
}
