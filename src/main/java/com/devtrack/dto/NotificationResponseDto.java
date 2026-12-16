package com.devtrack.dto;

import java.time.LocalDateTime;

public record NotificationResponseDto(
        String id,
        String message,
        String type,
        String relatedResourceId,
        boolean read,
        LocalDateTime createdAt,
        LocalDateTime readAt
) {}
