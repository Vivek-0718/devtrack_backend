package com.devtrack.repository;

import com.devtrack.entity.RevokedAccessToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface RevokedAccessTokenRepository extends JpaRepository<RevokedAccessToken, String> {
    boolean existsByTokenHashAndExpiresAtAfter(String tokenHash, LocalDateTime now);
}
