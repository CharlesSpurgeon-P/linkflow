package com.linkflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String baseUrl,
        ShortCode shortCode,
        Jwt jwt,
        Cache cache,
        RateLimit rateLimit
) {

    public record ShortCode(int length, int maxAttempts) {
    }

    public record Jwt(String secret, Duration expiration) {
    }

    public record Cache(Duration linkTtl) {
    }

    public record RateLimit(boolean enabled, Duration window, int redirectLimit, int authLimit, int apiLimit) {
    }
}
