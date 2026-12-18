package com.devtrack.config;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private JwtService jwtService;
    private UserDetails user;

    // 32-byte test-only key; never use test keys in production.
    private static final String SECRET = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes());

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
        ReflectionTestUtils.setField(jwtService, "expiration", 60_000L);
        user = User.withUsername("jane@example.com").password("encoded").authorities("ROLE_DEVELOPER").build();
    }

    @Test
    void generatesTokenWithExpectedSubject() {
        String token = jwtService.generateToken(user);
        assertNotNull(token);
        assertEquals("jane@example.com", jwtService.extractUsername(token));
    }

    @Test
    void acceptsTokenForMatchingUserBeforeExpiry() {
        String token = jwtService.generateToken(user);
        assertTrue(jwtService.isTokenValid(token, user));
    }

    @Test
    void rejectsTokenForDifferentUser() {
        String token = jwtService.generateToken(user);
        UserDetails other = User.withUsername("other@example.com").password("encoded").authorities("ROLE_DEVELOPER").build();
        assertFalse(jwtService.isTokenValid(token, other));
    }

    @Test
    void extractsExpirationFromAccessToken() {
        String token = jwtService.generateToken(user);
        assertNotNull(jwtService.extractExpiration(token));
    }

    @Test
    void exposesExpirationInSeconds() {
        assertEquals(60, jwtService.getExpirationSeconds());
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        String token = jwtService.generateToken(user);
        ReflectionTestUtils.setField(jwtService, "secret", Base64.getEncoder().encodeToString(
                "abcdef0123456789abcdef0123456789".getBytes()));
        assertThrows(JwtException.class, () -> jwtService.extractUsername(token));
    }

    @Test
    void rejectsMalformedToken() {
        assertThrows(JwtException.class, () -> jwtService.extractUsername("not.a.jwt"));
    }

    @Test
    void rejectsExpiredToken() {
        ReflectionTestUtils.setField(jwtService, "expiration", -1000L);
        String expiredToken = jwtService.generateToken(user);

        assertThrows(JwtException.class, () -> jwtService.isTokenValid(expiredToken, user));
    }
}
