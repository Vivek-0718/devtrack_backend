package com.devtrack.controller;

import com.devtrack.dto.ProjectDeleteResponseDto;
import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.enums.ProjectStatus;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.GlobalExceptionHandler;
import com.devtrack.service.ProjectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProjectControllerCoverageTest {
    private ProjectService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ProjectService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ProjectController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void listsProjects() throws Exception {
        ProjectResponseDto response = new ProjectResponseDto();
        response.setId("p-1"); response.setName("Project");
        when(service.getAllProjects()).thenReturn(java.util.List.of(response));

        mvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("p-1"))
                .andExpect(jsonPath("$[0].name").value("Project"));
        verify(service).getAllProjects();
    }

    @Test
    void updatesProject() throws Exception {
        ProjectResponseDto response = new ProjectResponseDto();
        response.setId("p-1"); response.setName("Updated");
        when(service.updateProjectById(eq("p-1"), any())).thenReturn(response);

        mvc.perform(put("/api/project/p-1")
                        .contentType("application/json")
                        .content("""
                                {"name":"Updated","description":"Updated description","projectStatus":"ACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated"));
        verify(service).updateProjectById(eq("p-1"), any());
    }

    @Test
    void deletesProject() throws Exception {
        ProjectResponseDto project = new ProjectResponseDto();
        project.setId("p-1"); project.setName("Project");
        when(service.deleteProjectById("p-1")).thenReturn(new ProjectDeleteResponseDto(project, true));

        mvc.perform(delete("/api/project/p-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true))
                .andExpect(jsonPath("$.projectResponseDto.id").value("p-1"));
        verify(service).deleteProjectById("p-1");
    }

    @Test
    void returns403WhenProjectAccessIsDenied() throws Exception {
        when(service.getProjectById("p-1"))
                .thenThrow(new AccessDeniedException("Access denied"));

        mvc.perform(get("/api/project/p-1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Access denied"));
    }
}
