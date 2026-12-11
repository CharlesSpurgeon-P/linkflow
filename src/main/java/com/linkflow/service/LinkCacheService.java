package com.linkflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkflow.config.AppProperties;
import com.linkflow.dto.url.CachedLink;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class LinkCacheService {

    private static final String KEY_PREFIX = "link:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final Clock clock;

    public Optional<CachedLink> get(String shortCode) {
        try {
            String json = redisTemplate.opsForValue().get(key(shortCode));
            return json == null ? Optional.empty() : Optional.of(objectMapper.readValue(json, CachedLink.class));
        } catch (Exception ex) {
            log.warn("Cache read failed for {}: {}", shortCode, ex.getMessage());
            return Optional.empty();
        }
    }

    public void put(String shortCode, CachedLink link) {
        Duration ttl = ttlFor(link);
        if (ttl.isZero() || ttl.isNegative()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key(shortCode), objectMapper.writeValueAsString(link), ttl);
        } catch (Exception ex) {
            log.warn("Cache write failed for {}: {}", shortCode, ex.getMessage());
        }
    }

    public void evict(String... shortCodes) {
        try {
            redisTemplate.delete(Arrays.stream(shortCodes).distinct().map(LinkCacheService::key).toList());
        } catch (Exception ex) {
            log.warn("Cache eviction failed for {}: {}", Arrays.toString(shortCodes), ex.getMessage());
        }
    }

    public void evictAfterCommit(String... shortCodes) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            evict(shortCodes);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                evict(shortCodes);
            }
        });
    }

    private Duration ttlFor(CachedLink link) {
        Duration defaultTtl = properties.cache().linkTtl();
        if (link.expiresAt() == null) {
            return defaultTtl;
        }
        Duration untilExpiry = Duration.between(Instant.now(clock), link.expiresAt());
        return untilExpiry.compareTo(defaultTtl) < 0 ? untilExpiry : defaultTtl;
    }

    private static String key(String shortCode) {
        return KEY_PREFIX + shortCode;
    }
}
