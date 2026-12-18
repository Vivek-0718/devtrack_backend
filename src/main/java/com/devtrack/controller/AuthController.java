package com.devtrack.controller;

import com.devtrack.config.AuthService;
import com.devtrack.dto.AuthRequestDto;
import com.devtrack.dto.AuthResponseDto;
import com.devtrack.dto.UserResponseDto;
import com.devtrack.service.RefreshTokenService;
import com.devtrack.service.RevokedAccessTokenService;
import com.devtrack.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;

import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public static final String REFRESH_COOKIE_NAME = "DEVTRACK_REFRESH";

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final RevokedAccessTokenService revokedAccessTokenService;
    private final UserService userService;
    private final boolean cookieSecure;
    private final String cookieSameSite;
    private final Set<String> allowedOrigins;

    public AuthController(
            AuthService authService,
            RefreshTokenService refreshTokenService,
            RevokedAccessTokenService revokedAccessTokenService,
            UserService userService,
            @Value("${app.auth.cookie-secure:false}") boolean cookieSecure,
            @Value("${app.auth.cookie-same-site:Lax}") String cookieSameSite,
            @Value("${app.cors.allowed-origins:http://localhost:5173}") String allowedOrigins) {
        if ("None".equalsIgnoreCase(cookieSameSite) && !cookieSecure) {
            throw new IllegalArgumentException("SameSite=None requires a Secure refresh cookie");
        }
        this.authService = authService;
        this.refreshTokenService = refreshTokenService;
        this.revokedAccessTokenService = revokedAccessTokenService;
        this.userService = userService;
        this.cookieSecure = cookieSecure;
        this.cookieSameSite = cookieSameSite;
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> validateLogin(@Valid @RequestBody AuthRequestDto authRequestDto) {
        AuthResponseDto response = authService.login(authRequestDto);
        RefreshTokenService.IssuedRefreshToken refresh = refreshTokenService.issueForEmail(authRequestDto.getEmail());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(refresh.token()))
                .body(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponseDto> refresh(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken,
            @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origin) {
        validateBrowserOrigin(origin);
        RefreshTokenService.IssuedRefreshToken rotated = refreshTokenService.rotate(refreshToken);
        AuthResponseDto response = authService.issueAccessToken(rotated.user());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(rotated.token()))
                .body(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origin) {
        validateBrowserOrigin(origin);
        refreshTokenService.revoke(refreshToken);
        revokedAccessTokenService.revoke(extractBearerToken(authorization));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie())
                .build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponseDto> currentUser(Principal principal) {
        return ResponseEntity.ok(userService.getByEmail(principal.getName()));
    }

    private String refreshCookie(String token) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path("/api/auth")
                .maxAge(Duration.ofSeconds(refreshTokenService.getTtlSeconds()))
                .build()
                .toString();
    }

    private String clearRefreshCookie() {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path("/api/auth")
                .maxAge(Duration.ZERO)
                .build()
                .toString();
    }

    private void validateBrowserOrigin(String origin) {
        if (origin != null && !origin.isBlank() && !allowedOrigins.contains(origin)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Request origin is not allowed");
        }
    }

    private String extractBearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        return authorization.substring(7);
    }
}
