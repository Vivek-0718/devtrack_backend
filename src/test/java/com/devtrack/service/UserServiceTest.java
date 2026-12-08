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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {
    @Mock
    private UserMapper userMapper;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserRequestDto userRequestDto;

    @InjectMocks
    private UserService userService;

    @Test
    void shouldRegisterUserSuccessfully() {
        // Arrange
        User user = new User();
        User savedUser = new User();
        UserResponseDto expectedResponse = new UserResponseDto();

        when(userRequestDto.getEmail())
                .thenReturn("test@gmail.com");

        when(userRepository.existsByEmail("test@gmail.com"))
                .thenReturn(false);

        when(userMapper.toEntity(userRequestDto))
                .thenReturn(user);

        when(userRepository.save(user))
                .thenReturn(savedUser);

        when(userMapper.toResponse(savedUser))
                .thenReturn(expectedResponse);

        // Act
        UserResponseDto actualResponse =
                userService.registerNewUser(userRequestDto);

        // Assert
        assertSame(expectedResponse, actualResponse);

        verify(userRepository).existsByEmail("test@gmail.com");
        verify(userRepository).save(user);
        verify(userMapper).toEntity(userRequestDto);
        verify(userMapper).toResponse(savedUser);
    }
}
