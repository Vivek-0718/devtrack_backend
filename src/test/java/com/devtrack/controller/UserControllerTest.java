package com.devtrack.controller;

import com.devtrack.dto.UserResponseDto;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.EmailAlreadyExistsException;
import com.devtrack.exception.GlobalExceptionHandler;
import com.devtrack.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserControllerTest {

    private UserService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(UserService.class);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mvc = MockMvcBuilders.standaloneSetup(new UserController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void returns201ForSuccessfulRegistration() throws Exception {
        UserResponseDto response = new UserResponseDto(
                "u-1", "John", "john@gmail.com", UserRole.DEVELOPER, null);

        when(service.registerNewUser(any())).thenReturn(response);

        String requestJson = """
                {
                    "name": "John",
                    "email": "john@gmail.com",
                    "password": "password123"
                }
                """;

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("u-1"))
                .andExpect(jsonPath("$.name").value("John"))
                .andExpect(jsonPath("$.email").value("john@gmail.com"))
                .andExpect(jsonPath("$.role").value("DEVELOPER"));

        verify(service).registerNewUser(any());
    }

    @Test
    void returns409ForDuplicateEmail() throws Exception {
        when(service.registerNewUser(any()))
                .thenThrow(new EmailAlreadyExistsException(
                        "Email is already registered: john@gmail.com"));

        String requestJson = """
                {
                    "name": "John",
                    "email": "john@gmail.com",
                    "password": "password123"
                }
                """;

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.email")
                        .value("Email is already registered: john@gmail.com"));
    }

    @Test
    void returns400ForInvalidRequestAndDoesNotCallService() throws Exception {
        String invalidRequestJson = """
                {
                    "name": "",
                    "email": "bad-email",
                    "password": "short"
                }
                """;

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.name").exists())
                .andExpect(jsonPath("$.email").exists())
                .andExpect(jsonPath("$.password").exists());

        verifyNoInteractions(service);
    }

    @Test
    void returns400ForMalformedJson() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
