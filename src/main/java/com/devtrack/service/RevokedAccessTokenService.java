package com.devtrack.service;

import com.devtrack.entity.RevokedAccessToken;
import com.devtrack.repository.RevokedAccessTokenRepository;
import com.devtrack.config.JwtService;
import io.jsonwebtoken.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Date;

@Service
public class RevokedAccessTokenService {
    private final RevokedAccessTokenRepository repository;
    private final JwtService jwtService;

    public RevokedAccessTokenService(RevokedAccessTokenRepository repository, JwtService jwtService) {
        this.repository = repository;
        this.jwtService = jwtService;
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        try {
            Date expiration = jwtService.extractExpiration(rawToken);
            if (expiration.before(new Date())) {
                return;
            }
            String tokenHash = hash(rawToken);
            if (!repository.existsByTokenHashAndExpiresAtAfter(tokenHash, LocalDateTime.now())) {
                repository.save(new RevokedAccessToken(
                        tokenHash,
                        LocalDateTime.ofInstant(expiration.toInstant(), ZoneId.systemDefault()),
                        LocalDateTime.now()
                ));
            }
        } catch (JwtException | IllegalArgumentException ignored) {
            // An invalid/expired access token cannot be used again; refresh-token revocation still proceeds.
        }
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return false;
        }
        return repository.existsByTokenHashAndExpiresAtAfter(hash(rawToken), LocalDateTime.now());
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
