package com.devtrack.dto;

import java.time.LocalDateTime;

public record CommentResponseDto(
        String id,
        String taskId,
        String authorId,
        String authorName,
        String content,
        LocalDateTime createdAt
) {}
