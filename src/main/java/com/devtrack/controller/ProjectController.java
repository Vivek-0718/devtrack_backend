package com.devtrack.controller;

import com.devtrack.dto.ProjectDeleteResponseDto;
import com.devtrack.dto.ProjectRequestDto;
import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.dto.ProjectUpdateRequestDto;
import com.devtrack.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@RequestMapping("/api")
public class ProjectController {
    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping("/projects")
    public ResponseEntity<ProjectResponseDto> createProject(
            @Valid @RequestBody ProjectRequestDto request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(projectService.createProject(request));
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<ProjectResponseDto> getProjectById(
            @PathVariable String projectId) {

        return ResponseEntity.ok(
                projectService.getProjectById(projectId)
        );
    }

    @GetMapping("/projects")
    public ResponseEntity<List<ProjectResponseDto>> getAllProjects() {
        return ResponseEntity.ok(projectService.getAllProjects());
    }

    @PutMapping("/project/{projectId}")
    public ResponseEntity<ProjectResponseDto> updateProjectById(@PathVariable String projectId, @Valid @RequestBody ProjectUpdateRequestDto projectUpdateRequestDto ){
        return ResponseEntity.ok(projectService.updateProjectById(projectId, projectUpdateRequestDto));
    }

    @DeleteMapping("/project/{projectId}")
    public ResponseEntity<ProjectDeleteResponseDto> deleteProjectById(@PathVariable String projectId) {
        return ResponseEntity.ok(projectService.deleteProjectById(projectId));
    }
}
