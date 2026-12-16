package com.devtrack.dto;

import java.time.LocalDateTime;

public record ActivityLogResponseDto(
        String id,
        String taskId,
        String actorId,
        String actorName,
        String action,
        String description,
        LocalDateTime createdAt
) {}
