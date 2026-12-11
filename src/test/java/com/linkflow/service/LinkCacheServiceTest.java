package com.linkflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.linkflow.dto.url.CachedLink;
import com.linkflow.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LinkCacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();
    private LinkCacheService cacheService;

    @BeforeEach
    void setUp() {
        cacheService = new LinkCacheService(redisTemplate, objectMapper, TestFixtures.properties(), TestFixtures.clock());
    }

    @Test
    void putUsesDefaultTtlForLinksWithoutExpiry() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        cacheService.put("abc1234", new CachedLink(1L, "https://example.com", null, true));

        verify(valueOperations).set(eq("link:abc1234"), anyString(), eq(Duration.ofHours(1)));
    }

    @Test
    void putCapsTtlAtLinkExpiry() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        CachedLink link = new CachedLink(1L, "https://example.com", TestFixtures.NOW.plus(Duration.ofMinutes(10)), true);

        cacheService.put("abc1234", link);

        verify(valueOperations).set(eq("link:abc1234"), anyString(), eq(Duration.ofMinutes(10)));
    }

    @Test
    void putSkipsAlreadyExpiredLinks() {
        cacheService.put("abc1234", new CachedLink(1L, "https://example.com", TestFixtures.NOW.minusSeconds(5), true));

        verifyNoInteractions(redisTemplate);
    }

    @Test
    void getDeserializesCachedValue() throws Exception {
        CachedLink link = new CachedLink(1L, "https://example.com", TestFixtures.NOW.plusSeconds(60), true);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("link:abc1234")).thenReturn(objectMapper.writeValueAsString(link));

        assertThat(cacheService.get("abc1234")).contains(link);
    }

    @Test
    void getFailsOpenWhenRedisIsDown() {
        when(redisTemplate.opsForValue()).thenThrow(new RedisConnectionFailureException("down"));

        assertThat(cacheService.get("abc1234")).isEmpty();
    }
}
