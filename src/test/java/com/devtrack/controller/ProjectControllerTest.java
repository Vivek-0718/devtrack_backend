package com.devtrack.controller;

import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.enums.ProjectStatus;
import com.devtrack.exception.GlobalExceptionHandler;
import com.devtrack.service.ProjectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProjectControllerTest {

    private ProjectService projectService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        projectService = mock(ProjectService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mvc = MockMvcBuilders.standaloneSetup(new ProjectController(projectService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void createsProjectAndReturnsOwnerDetails() throws Exception {
        when(projectService.createProject(any())).thenReturn(
                new ProjectResponseDto("project-1", "DevTrack", "Project tracker",
                        "manager-1", "MANAGER", LocalDateTime.of(2026, 12, 10, 4, 15), LocalDate.of(22, 2, 23), LocalDate.of(27, 2, 23), ProjectStatus.ACTIVE));

        mvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"DevTrack","description":"Project tracker"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("project-1"))
                .andExpect(jsonPath("$.name").value("DevTrack"))
                .andExpect(jsonPath("$.description").value("Project tracker"))
                .andExpect(jsonPath("$.ownerId").value("manager-1"))
                .andExpect(jsonPath("$.ownerName").value("MANAGER"));

        verify(projectService).createProject(any());
    }

    @Test
    void rejectsBlankProjectNameBeforeCallingService() throws Exception {
        mvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","description":"Project tracker"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.name").exists());

        verifyNoInteractions(projectService);
    }

    @Test
    void getsProjectByIdAndReturnsProjectDetails() throws Exception {
        when(projectService.getProjectById("project-1")).thenReturn(
                new ProjectResponseDto("project-1", "DevTrack", "Project tracker",
                        "manager-1", "MANAGER", LocalDateTime.of(2026, 12, 10, 4, 15), LocalDate.of(23, 3, 16), LocalDate.of(27, 12, 16), ProjectStatus.ACTIVE));

        mvc.perform(get("/api/projects/project-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("project-1"))
                .andExpect(jsonPath("$.name").value("DevTrack"))
                .andExpect(jsonPath("$.ownerId").value("manager-1"));

        verify(projectService).getProjectById("project-1");
    }

}
