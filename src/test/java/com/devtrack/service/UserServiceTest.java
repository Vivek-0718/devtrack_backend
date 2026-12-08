
package com.devtrack.service;

import com.devtrack.dto.UserRequestDto;
import com.devtrack.dto.UserResponseDto;
import com.devtrack.entity.User;
import com.devtrack.mapper.UserMapper;
import com.devtrack.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserService userService;

    @Test
    void shouldRegisterUserSuccessfully() {

        // Arrange
        UserRequestDto request = new UserRequestDto(
                "John",
                "john@gmail.com",
                "password123"
        );

        User user = new User();
        User savedUser = new User();

        UserResponseDto expectedResponse =
                new UserResponseDto(
                        "1",
                        "John",
                        "john@gmail.com",
                        null,
                        null
                );

        when(userRepository.existsByEmail("john@gmail.com"))
                .thenReturn(false);

        when(userMapper.toEntity(request))
                .thenReturn(user);

        when(userRepository.save(user))
                .thenReturn(savedUser);

        when(userMapper.toResponse(savedUser))
                .thenReturn(expectedResponse);

        // Act
        UserResponseDto actualResponse =
                userService.registerNewUser(request);

        // Assert
        assertSame(expectedResponse, actualResponse);

        verify(userRepository).existsByEmail("john@gmail.com");
        verify(userMapper).toEntity(request);
        verify(userRepository).save(user);
        verify(userMapper).toResponse(savedUser);
    }
}
