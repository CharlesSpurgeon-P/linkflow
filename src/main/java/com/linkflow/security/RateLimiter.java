package com.linkflow.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimiter {

    private static final RedisScript<Long> INCREMENT_WITH_EXPIRY = new DefaultRedisScript<>("""
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return current
            """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final Clock clock;

    public RateLimitResult tryConsume(String key, int limit, Duration window) {
        long windowSeconds = window.toSeconds();
        long now = Instant.now(clock).getEpochSecond();
        long windowIndex = now / windowSeconds;
        long retryAfter = (windowIndex + 1) * windowSeconds - now;
        String redisKey = "rate:" + key + ":" + windowIndex;
        try {
            Long count = redisTemplate.execute(INCREMENT_WITH_EXPIRY, List.of(redisKey), String.valueOf(windowSeconds));
            long current = count == null ? 0 : count;
            return new RateLimitResult(current <= limit, limit, Math.max(0, limit - current), retryAfter);
        } catch (RuntimeException ex) {
            log.warn("Rate limiter unavailable, allowing request: {}", ex.getMessage());
            return new RateLimitResult(true, limit, limit, 0);
        }
    }
}
