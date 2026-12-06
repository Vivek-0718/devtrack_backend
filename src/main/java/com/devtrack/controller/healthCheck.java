package com.devtrack.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class healthCheck {
    @GetMapping("/api/health")
    public ResponseEntity<UserResponse> healthCheckUp(){
        return ResponseEntity.ok(new UserResponse("Up","DevTrack"));
    }
}
