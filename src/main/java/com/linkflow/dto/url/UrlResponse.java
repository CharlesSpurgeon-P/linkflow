package com.linkflow.dto.url;

import java.time.Instant;

public record UrlResponse(
        Long id,
        String shortCode,
        String shortUrl,
        String originalUrl,
        boolean customAlias,
        boolean active,
        boolean expired,
        Instant expiresAt,
        long clickCount,
        Instant createdAt,
        Instant updatedAt
) {
}
