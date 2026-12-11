package com.linkflow.support;

import com.linkflow.config.AppProperties;
import com.linkflow.entity.ShortUrl;
import com.linkflow.entity.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

public final class TestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-11T10:00:30Z");
    public static final String JWT_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    private TestFixtures() {
    }

    public static AppProperties properties() {
        return properties(Duration.ofHours(1));
    }

    public static AppProperties properties(Duration jwtExpiration) {
        return new AppProperties(
                "http://localhost:8080",
                new AppProperties.ShortCode(7, 5),
                new AppProperties.Jwt(JWT_SECRET, jwtExpiration),
                new AppProperties.Cache(Duration.ofHours(1)),
                new AppProperties.RateLimit(true, Duration.ofMinutes(1), 120, 10, 60));
    }

    public static Clock clock() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }

    public static User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setName("Charles");
        user.setEmail("charles@example.com");
        user.setPasswordHash("hash");
        return user;
    }

    public static ShortUrl shortUrl(Long id, String code, User owner) {
        ShortUrl shortUrl = new ShortUrl();
        shortUrl.setId(id);
        shortUrl.setShortCode(code);
        shortUrl.setOriginalUrl("https://example.com/articles/spring-boot");
        shortUrl.setUser(owner);
        shortUrl.setActive(true);
        return shortUrl;
    }
}
