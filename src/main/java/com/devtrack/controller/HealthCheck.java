package com.devtrack.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthCheck {
    @GetMapping("/api/health")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> healthCheckUp() {
        return ResponseEntity.ok(new UserResponse("Up", "DevTrack"));
    }
}
