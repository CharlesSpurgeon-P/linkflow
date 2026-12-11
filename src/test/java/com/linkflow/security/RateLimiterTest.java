package com.linkflow.security;

import com.linkflow.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimiterTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    private RateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new RateLimiter(redisTemplate, TestFixtures.clock());
    }

    @Test
    void allowsRequestsWithinLimit() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(3L);

        RateLimitResult result = rateLimiter.tryConsume("auth:1.2.3.4", 10, Duration.ofMinutes(1));

        assertThat(result.allowed()).isTrue();
        assertThat(result.remaining()).isEqualTo(7);
    }

    @Test
    void blocksRequestsOverLimitWithRetryAfter() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(11L);

        RateLimitResult result = rateLimiter.tryConsume("auth:1.2.3.4", 10, Duration.ofMinutes(1));

        assertThat(result.allowed()).isFalse();
        assertThat(result.remaining()).isZero();
        assertThat(result.retryAfterSeconds()).isEqualTo(30);
    }

    @Test
    void failsOpenWhenRedisIsDown() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any()))
                .thenThrow(new RedisConnectionFailureException("down"));

        assertThat(rateLimiter.tryConsume("auth:1.2.3.4", 10, Duration.ofMinutes(1)).allowed()).isTrue();
    }
}
