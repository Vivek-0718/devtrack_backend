package com.devtrack.controller;

import com.devtrack.dto.BugAssignmentRequestDto;
import com.devtrack.dto.BugRequestDto;
import com.devtrack.dto.BugResponseDto;
import com.devtrack.dto.BugStatusRequestDto;
import com.devtrack.service.BugService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class BugController {
    private final BugService bugService;

    public BugController(BugService bugService) {
        this.bugService = bugService;
    }

    @PostMapping("/projects/{projectId}/bugs")
    public ResponseEntity<BugResponseDto> reportBug(
            @PathVariable String projectId,
            @Valid @RequestBody BugRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bugService.reportBug(projectId, request));
    }

    @GetMapping("/bugs")
    public ResponseEntity<List<BugResponseDto>> listAccessibleBugs() {
        return ResponseEntity.ok(bugService.listAccessibleBugs());
    }

    @GetMapping("/projects/{projectId}/bugs")
    public ResponseEntity<List<BugResponseDto>> listProjectBugs(@PathVariable String projectId) {
        return ResponseEntity.ok(bugService.listProjectBugs(projectId));
    }

    @GetMapping("/bugs/{bugId}")
    public ResponseEntity<BugResponseDto> getBug(@PathVariable String bugId) {
        return ResponseEntity.ok(bugService.getBug(bugId));
    }

    @PatchMapping("/bugs/{bugId}/assignee")
    public ResponseEntity<BugResponseDto> assignBug(
            @PathVariable String bugId,
            @Valid @RequestBody BugAssignmentRequestDto request) {
        return ResponseEntity.ok(bugService.assignBug(bugId, request.getAssignedToUserId()));
    }

    @PatchMapping("/bugs/{bugId}/status")
    public ResponseEntity<BugResponseDto> updateBugStatus(
            @PathVariable String bugId,
            @Valid @RequestBody BugStatusRequestDto request) {
        return ResponseEntity.ok(bugService.updateBugStatus(bugId, request.getStatus()));
    }
}
