package com.linkflow.dto.url;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;

public record UpdateUrlRequest(
        @Pattern(regexp = "^[A-Za-z0-9_-]{3,30}$",
                message = "Alias must be 3-30 characters using letters, digits, '-' or '_'")
        String customAlias,

        @Future(message = "Expiration must be in the future")
        Instant expiresAt,

        Boolean removeExpiration,

        Boolean active
) {
}
