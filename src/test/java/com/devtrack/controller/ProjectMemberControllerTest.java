package com.devtrack.controller;

import com.devtrack.exception.GlobalExceptionHandler;
import com.devtrack.service.ProjectMemberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProjectMemberControllerTest {

    private ProjectMemberService projectMemberService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        projectMemberService = mock(ProjectMemberService.class);
        mvc = MockMvcBuilders.standaloneSetup(
                        new ProjectMemberController(projectMemberService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void addsMemberAndReturns201() throws Exception {
        mvc.perform(post("/api/projects/project-1/members/developer-1"))
                .andExpect(status().isCreated());

        verify(projectMemberService).addMember("project-1", "developer-1");
    }

    @Test
    void propagatesServiceFailure() throws Exception {
        doThrow(new IllegalArgumentException("Developer is already a project member"))
                .when(projectMemberService).addMember("project-1", "developer-1");

        mvc.perform(post("/api/projects/project-1/members/developer-1"))
                .andExpect(status().isInternalServerError());

        verify(projectMemberService).addMember("project-1", "developer-1");
    }
}
