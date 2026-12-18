package com.devtrack.controller;

import com.devtrack.config.AuthService;
import com.devtrack.dto.AuthResponseDto;
import com.devtrack.dto.UserResponseDto;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.GlobalExceptionHandler;
import com.devtrack.service.RefreshTokenService;
import com.devtrack.service.RevokedAccessTokenService;
import com.devtrack.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest {
    private AuthService authService;
    private RefreshTokenService refreshTokenService;
    private RevokedAccessTokenService revokedAccessTokenService;
    private UserService userService;
    private MockMvc mvc;
    private User user;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        refreshTokenService = mock(RefreshTokenService.class);
        revokedAccessTokenService = mock(RevokedAccessTokenService.class);
        userService = mock(UserService.class);

        user = new User();
        user.setId("user-1");
        user.setName("Jane Doe");
        user.setEmail("jane@example.com");
        user.setRole(UserRole.DEVELOPER);
        user.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));

        when(refreshTokenService.getTtlSeconds()).thenReturn(604800L);
        when(refreshTokenService.issueForEmail("jane@example.com"))
                .thenReturn(new RefreshTokenService.IssuedRefreshToken(user, "refresh-token"));

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(
                        authService, refreshTokenService, revokedAccessTokenService, userService,
                        false, "Lax", "http://localhost:5173"))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void returnsAccessTokenAndSetsHttpOnlyRefreshCookieForValidLogin() throws Exception {
        when(authService.login(any())).thenReturn(new AuthResponseDto("jwt-value", "Bearer", 900));

        String body = """
                {"email":"jane@example.com","password":"password123"}
                """;

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-value"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("DEVTRACK_REFRESH=refresh-token"),
                                org.hamcrest.Matchers.containsString("HttpOnly"),
                                org.hamcrest.Matchers.containsString("Path=/api/auth"),
                                org.hamcrest.Matchers.containsString("SameSite=Lax"))));
        verify(authService).login(any());
        verify(refreshTokenService).issueForEmail("jane@example.com");
    }

    @Test
    void rejectsInvalidEmailAndBlankPasswordBeforeCallingServices() throws Exception {
        String body = """
                {"email":"not-an-email","password":""}
                """;
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.email").exists())
                .andExpect(jsonPath("$.password").exists());
        verifyNoInteractions(authService, refreshTokenService);
    }

    @Test
    void returnsAuthenticatedProfileFromMeEndpoint() throws Exception {
        UserResponseDto profile = new UserResponseDto(
                "user-1", "Jane Doe", "jane@example.com", UserRole.DEVELOPER,
                LocalDateTime.of(2026, 12, 1, 10, 0));
        when(userService.getByEmail("jane@example.com")).thenReturn(profile);

        mvc.perform(get("/api/auth/me").principal(() -> "jane@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-1"))
                .andExpect(jsonPath("$.email").value("jane@example.com"))
                .andExpect(jsonPath("$.role").value("DEVELOPER"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void rotatesRefreshCookieWhenRefreshingSession() throws Exception {
        when(refreshTokenService.rotate("old-refresh"))
                .thenReturn(new RefreshTokenService.IssuedRefreshToken(user, "new-refresh"));
        when(authService.issueAccessToken(user))
                .thenReturn(new AuthResponseDto("new-access", "Bearer", 900));

        mvc.perform(post("/api/auth/refresh").cookie(
                        new jakarta.servlet.http.Cookie(AuthController.REFRESH_COOKIE_NAME, "old-refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("DEVTRACK_REFRESH=new-refresh")));

        verify(refreshTokenService).rotate("old-refresh");
        verify(authService).issueAccessToken(user);
    }

    @Test
    void refreshRejectsUntrustedBrowserOrigin() throws Exception {
        mvc.perform(post("/api/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie(AuthController.REFRESH_COOKIE_NAME, "old-refresh"))
                        .header(HttpHeaders.ORIGIN, "https://untrusted.example"))
                .andExpect(status().isForbidden());

        verify(refreshTokenService, never()).rotate(anyString());
    }

    @Test
    void logoutRevokesRefreshAndAccessTokensAndClearsCookie() throws Exception {
        mvc.perform(post("/api/auth/logout")
                        .cookie(new jakarta.servlet.http.Cookie(AuthController.REFRESH_COOKIE_NAME, "refresh-value"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer access-value")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("DEVTRACK_REFRESH="),
                                org.hamcrest.Matchers.containsString("Max-Age=0"),
                                org.hamcrest.Matchers.containsString("HttpOnly"))));

        verify(refreshTokenService).revoke("refresh-value");
        verify(revokedAccessTokenService).revoke("access-value");
    }
}
