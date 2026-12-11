package com.linkflow.dto.url;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateUrlRequest(
        @NotBlank(message = "URL is required")
        @Size(max = 2048, message = "URL must not exceed 2048 characters")
        String url,

        @Pattern(regexp = "^[A-Za-z0-9_-]{3,30}$",
                message = "Alias must be 3-30 characters using letters, digits, '-' or '_'")
        String customAlias,

        @Future(message = "Expiration must be in the future")
        Instant expiresAt
) {
}
