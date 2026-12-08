package com.devtrack.service;
import com.devtrack.dto.*;
import com.devtrack.entity.User;
import com.devtrack.exception.EmailAlreadyExistsException;
import com.devtrack.mapper.UserMapper;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
 @Mock UserRepository userRepository;
 @Mock UserMapper userMapper;
 @InjectMocks UserService userService;

 @Test void shouldRegisterUserSuccessfully() {
  UserRequestDto request = new UserRequestDto("John","john@gmail.com","password123");
  User mapped = new User(); User saved = new User();
  UserResponseDto expected = new UserResponseDto();
  when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
  when(userMapper.toEntity(request)).thenReturn(mapped);
  when(userRepository.save(mapped)).thenReturn(saved);
  when(userMapper.toResponse(saved)).thenReturn(expected);
  UserResponseDto actual = userService.registerNewUser(request);
  assertSame(expected,actual);
  verify(userRepository).existsByEmail("john@gmail.com");
  verify(userMapper).toEntity(request);
  verify(userRepository).save(mapped);
  verify(userMapper).toResponse(saved);
 }
 @Test void shouldThrowWhenEmailAlreadyExists() {
  UserRequestDto request = new UserRequestDto("John","john@gmail.com","password123");
  when(userRepository.existsByEmail(request.getEmail())).thenReturn(true);
  EmailAlreadyExistsException ex = assertThrows(EmailAlreadyExistsException.class,
    () -> userService.registerNewUser(request));
  assertEquals("Email is already registered: john@gmail.com",ex.getMessage());
  verify(userRepository).existsByEmail("john@gmail.com");
  verify(userRepository,never()).save(any(User.class));
  verifyNoInteractions(userMapper);
 }
}
