package com.devtrack.service;

import com.devtrack.entity.RefreshToken;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.repository.RefreshTokenRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private UserRepository userRepository;

    private RefreshTokenService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(refreshTokenRepository, userRepository, 604800000L);
        user = new User();
        user.setId("user-1");
        user.setEmail("jane@example.com");
        user.setPassword("encoded-password");
        user.setRole(UserRole.DEVELOPER);
    }

    @Test
    void storesOnlyHashOfNewRefreshToken() {
        when(userRepository.findByEmail("jane@example.com")).thenReturn(user);
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefreshTokenService.IssuedRefreshToken issued = service.issueForEmail("jane@example.com");

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        assertNotNull(issued.token());
        assertTrue(issued.token().length() >= 80);
        assertNotEquals(issued.token(), captor.getValue().getTokenHash());
        assertEquals(604800, service.getTtlSeconds());
    }

    @Test
    void rotatesValidRefreshTokenAndRevokesThePreviousToken() {
        RefreshToken existing = new RefreshToken();
        existing.setUser(user);
        existing.setTokenHash("old-hash");
        existing.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefreshTokenService.IssuedRefreshToken rotated = service.rotate("old-refresh-value");

        assertNotNull(existing.getRevokedAt());
        assertNotNull(rotated.token());
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    void rejectsReplayedRefreshToken() {
        RefreshToken existing = new RefreshToken();
        existing.setUser(user);
        existing.setExpiresAt(LocalDateTime.now().plusDays(1));
        existing.setRevokedAt(LocalDateTime.now().minusMinutes(1));
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));

        assertThrows(ResponseStatusException.class, () -> service.rotate("replayed-token"));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void rejectsExpiredRefreshToken() {
        RefreshToken existing = new RefreshToken();
        existing.setUser(user);
        existing.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));

        assertThrows(ResponseStatusException.class, () -> service.rotate("expired-token"));
        verify(refreshTokenRepository, never()).save(any());
    }
}
