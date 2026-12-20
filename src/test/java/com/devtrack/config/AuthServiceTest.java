package com.devtrack.config;

import com.devtrack.dto.AuthRequestDto;
import com.devtrack.dto.AuthResponseDto;
import com.devtrack.enums.UserRole;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    AuthenticationManager authenticationManager;
    @Mock
    JwtService jwtService;
    @InjectMocks
    AuthService authService;
    @Mock
    UserRepository userRepository;   // new: AuthService now needs it

    @BeforeEach
    void setUp() {
        // @Value isn't injected in plain Mockito tests
        ReflectionTestUtils.setField(authService, "cookieSecure", false);
    }

    @Test
    void authenticatesCredentialsAndReturnsJwtCookie() {
        AuthRequestDto request = new AuthRequestDto("jane@example.com", "password123");
        UserDetails principal = org.springframework.security.core.userdetails.User
                .withUsername("jane@example.com")
                .password("encoded")
                .authorities("ROLE_DEVELOPER")
                .build();
        Authentication authenticated = mock(Authentication.class);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authenticated);
        when(authenticated.getPrincipal()).thenReturn(principal);
        when(jwtService.generateToken(principal)).thenReturn("signed.jwt.token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);   // still used for the cookie max age

        // your entity, not Spring's User (adjust package, setters and id type to match)
        com.devtrack.entity.User entity = new com.devtrack.entity.User();
        entity.setId("1");
        entity.setName("Jane");
        entity.setEmail("jane@example.com");
        entity.setRole(UserRole.DEVELOPER);
        when(userRepository.findByEmail("jane@example.com")).thenReturn(entity);

        AuthService.LoginResult result = authService.login(request);

        // user in the response body
        assertEquals("jane@example.com", result.user().getEmail());
        assertEquals("Jane", result.user().getName());
        assertEquals(UserRole.DEVELOPER, result.user().getRole());

        // jwt cookie
        ResponseCookie cookie = result.cookie();
        assertEquals("jwt", cookie.getName());
        assertEquals("signed.jwt.token", cookie.getValue());
        assertTrue(cookie.isHttpOnly());
        assertFalse(cookie.isSecure());
        assertEquals("Lax", cookie.getSameSite());
        assertEquals("/", cookie.getPath());
        assertEquals(Duration.ofSeconds(3600), cookie.getMaxAge());

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        verify(jwtService).generateToken(principal);
    }

    @Test
    void clearCookieExpiresJwtCookie() {
        ResponseCookie cookie = authService.clearCookie();

        assertEquals("jwt", cookie.getName());
        assertEquals("", cookie.getValue());
        assertEquals(Duration.ZERO, cookie.getMaxAge());
        assertTrue(cookie.isHttpOnly());
    }

    @Test
    void propagatesAuthenticationFailureWithoutGeneratingToken() {
        AuthRequestDto request = new AuthRequestDto("jane@example.com", "wrong-password");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new org.springframework.security.authentication.BadCredentialsException("Bad credentials"));

        assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
                () -> authService.login(request));
        verify(jwtService, never()).generateToken(any());
    }
}
