package com.devtrack.controller;

import com.devtrack.dto.BugAssignmentRequestDto;
import com.devtrack.dto.BugRequestDto;
import com.devtrack.dto.BugResponseDto;
import com.devtrack.dto.BugStatusRequestDto;
import com.devtrack.enums.BugSeverity;
import com.devtrack.enums.BugStatus;
import com.devtrack.service.BugService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BugControllerTest {
    @Mock private BugService bugService;
    @InjectMocks private BugController bugController;

    @Test
    void reportBugReturnsCreated() {
        BugRequestDto request = new BugRequestDto("Login fails", "Login returns 500", BugSeverity.CRITICAL);
        BugResponseDto response = new BugResponseDto();
        when(bugService.reportBug("project-1", request)).thenReturn(response);

        ResponseEntity<BugResponseDto> result = bugController.reportBug("project-1", request);

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertEquals(response, result.getBody());
    }

    @Test
    void listsAccessibleBugsWithoutRequiringProjectId() {
        List<BugResponseDto> response = List.of(new BugResponseDto());
        when(bugService.listAccessibleBugs()).thenReturn(response);

        ResponseEntity<List<BugResponseDto>> result = bugController.listAccessibleBugs();

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(response, result.getBody());
    }

    @Test
    void listProjectBugsReturnsOk() {
        List<BugResponseDto> response = List.of(new BugResponseDto());
        when(bugService.listProjectBugs("project-1")).thenReturn(response);

        ResponseEntity<List<BugResponseDto>> result = bugController.listProjectBugs("project-1");

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(response, result.getBody());
    }

    @Test
    void getBugReturnsOk() {
        BugResponseDto response = new BugResponseDto();
        when(bugService.getBug("bug-1")).thenReturn(response);

        ResponseEntity<BugResponseDto> result = bugController.getBug("bug-1");

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(response, result.getBody());
    }

    @Test
    void assignBugReturnsOk() {
        BugAssignmentRequestDto request = new BugAssignmentRequestDto("developer-1");
        BugResponseDto response = new BugResponseDto();
        when(bugService.assignBug("bug-1", "developer-1")).thenReturn(response);

        ResponseEntity<BugResponseDto> result = bugController.assignBug("bug-1", request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(response, result.getBody());
    }

    @Test
    void updateBugStatusReturnsOk() {
        BugStatusRequestDto request = new BugStatusRequestDto(BugStatus.IN_PROGRESS);
        BugResponseDto response = new BugResponseDto();
        when(bugService.updateBugStatus("bug-1", BugStatus.IN_PROGRESS)).thenReturn(response);

        ResponseEntity<BugResponseDto> result = bugController.updateBugStatus("bug-1", request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(response, result.getBody());
    }
}
