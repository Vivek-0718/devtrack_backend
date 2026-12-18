package com.devtrack.service;

import com.devtrack.dto.UserRequestDto;
import com.devtrack.dto.UserResponseDto;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.EmailAlreadyExistsException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.mapper.UserMapper;
import com.devtrack.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository, UserMapper userMapper) {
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

    @Transactional(readOnly = true)
    public UserResponseDto getByEmail(String email) {
        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("User not found");
        }
        return userMapper.toResponse(user);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<UserResponseDto> searchDevelopers(String search) {
        String normalizedSearch = search == null ? "" : search.trim();
        return userRepository.searchByRole(UserRole.DEVELOPER, normalizedSearch, PageRequest.of(0, 50))
                .stream()
                .map(userMapper::toResponse)
                .toList();
    }
}
