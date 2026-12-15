package com.devtrack.controller;

import com.devtrack.dto.UserResponseDto;
import com.devtrack.service.ProjectMemberService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectMemberController {

    private final ProjectMemberService projectMemberService;

    public ProjectMemberController(ProjectMemberService projectMemberService) {
        this.projectMemberService = projectMemberService;
    }

    // Add developer to project.
    @PostMapping("/{projectId}/members/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Void> addMember(@PathVariable String projectId, @PathVariable String userId) {
        projectMemberService.addMember(projectId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    // Remove developer from project.
    @DeleteMapping("/{projectId}/members/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Void> removeMember(@PathVariable String projectId, @PathVariable String userId) {
        projectMemberService.removeMember(projectId, userId);
        return ResponseEntity.noContent().build();
    }

    // Get project members.
    @GetMapping("/{projectId}/members")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public ResponseEntity<List<UserResponseDto>> getProjectMembers(@PathVariable String projectId) {
        List<UserResponseDto> members = projectMemberService.getProjectMembers(projectId);
        return ResponseEntity.ok(members);
    }
}