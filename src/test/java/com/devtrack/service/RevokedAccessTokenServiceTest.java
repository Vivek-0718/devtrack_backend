package com.devtrack.service;

import com.devtrack.config.JwtService;
import com.devtrack.entity.RevokedAccessToken;
import com.devtrack.repository.RevokedAccessTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RevokedAccessTokenServiceTest {
    @Mock private RevokedAccessTokenRepository repository;
    @Mock private JwtService jwtService;

    @Test
    void storesHashAndExpiryWhenRevokingAccessToken() {
        RevokedAccessTokenService service = new RevokedAccessTokenService(repository, jwtService);
        when(jwtService.extractExpiration("access-token")).thenReturn(
                Date.from(java.time.Instant.now().plusSeconds(600)));
        when(repository.existsByTokenHashAndExpiresAtAfter(anyString(), any(LocalDateTime.class)))
                .thenReturn(false);

        service.revoke("access-token");

        ArgumentCaptor<RevokedAccessToken> captor = ArgumentCaptor.forClass(RevokedAccessToken.class);
        verify(repository).save(captor.capture());
        assertNotEquals("access-token", captor.getValue().getTokenHash());
        assertTrue(captor.getValue().getExpiresAt().isAfter(LocalDateTime.now()));
        assertNotNull(captor.getValue().getRevokedAt());
    }

    @Test
    void doesNotPersistAlreadyExpiredAccessToken() {
        RevokedAccessTokenService service = new RevokedAccessTokenService(repository, jwtService);
        when(jwtService.extractExpiration("expired-token")).thenReturn(new Date(0));

        service.revoke("expired-token");

        verify(repository, never()).save(any());
    }

    @Test
    void checksRevocationUsingTokenHashAndCurrentTime() {
        RevokedAccessTokenService service = new RevokedAccessTokenService(repository, jwtService);
        when(repository.existsByTokenHashAndExpiresAtAfter(anyString(), any(LocalDateTime.class)))
                .thenReturn(true);

        assertTrue(service.isRevoked("access-token"));
        verify(repository).existsByTokenHashAndExpiresAtAfter(
                argThat(hash -> !hash.equals("access-token")), any(LocalDateTime.class));
    }
}
