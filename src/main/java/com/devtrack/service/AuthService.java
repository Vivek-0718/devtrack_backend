package com.devtrack.service;

import com.devtrack.dto.UserRequestDto;
import com.devtrack.dto.UserResponseDto;
import com.devtrack.entity.User;
import com.devtrack.exception.EmailAlreadyExistsException;
import com.devtrack.mapper.UserMapper;
import com.devtrack.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {
    private UserRepository userRepository;
    private UserMapper userMapper;

    public AuthService(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    public UserResponseDto registerNewUser(@Valid UserRequestDto userRequestDto) {
        if (userRepository.existsByEmail(userRequestDto.getEmail())) {
            throw new EmailAlreadyExistsException("Email is already registered: " + userRequestDto.getEmail());
        }
        User saved = userRepository.save(userMapper.toEntity(userRequestDto));
        return userMapper.toResponse(saved);
    }
}
