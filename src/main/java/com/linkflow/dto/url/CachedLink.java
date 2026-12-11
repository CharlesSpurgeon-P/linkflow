package com.linkflow.dto.url;

import java.time.Instant;

public record CachedLink(Long id, String originalUrl, Instant expiresAt, boolean active) {
}
