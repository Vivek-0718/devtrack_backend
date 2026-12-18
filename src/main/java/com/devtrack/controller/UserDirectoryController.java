package com.devtrack.controller;

import com.devtrack.dto.UserResponseDto;
import com.devtrack.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserDirectoryController {
    private final UserService userService;

    public UserDirectoryController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<List<UserResponseDto>> searchDevelopers(
            @RequestParam(defaultValue = "") String search) {
        return ResponseEntity.ok(userService.searchDevelopers(search));
    }
}
