package com.devtrack.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentRequestDto(
        @NotBlank(message = "Comment content cannot be blank")
        @Size(max = 2000, message = "Comment content cannot exceed 2000 characters")
        String content
) {}
