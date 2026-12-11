package com.linkflow.mapper;

import com.linkflow.config.AppProperties;
import com.linkflow.dto.url.CachedLink;
import com.linkflow.dto.url.UrlResponse;
import com.linkflow.entity.ShortUrl;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Component
public class UrlMapper {

    private final String baseUrl;
    private final Clock clock;

    public UrlMapper(AppProperties properties, Clock clock) {
        String configured = properties.baseUrl();
        this.baseUrl = configured.endsWith("/") ? configured.substring(0, configured.length() - 1) : configured;
        this.clock = clock;
    }

    public UrlResponse toResponse(ShortUrl shortUrl) {
        return new UrlResponse(
                shortUrl.getId(),
                shortUrl.getShortCode(),
                baseUrl + "/" + shortUrl.getShortCode(),
                shortUrl.getOriginalUrl(),
                shortUrl.isCustomAlias(),
                shortUrl.isActive(),
                shortUrl.isExpired(Instant.now(clock)),
                shortUrl.getExpiresAt(),
                shortUrl.getClickCount(),
                shortUrl.getCreatedAt(),
                shortUrl.getUpdatedAt());
    }

    public CachedLink toCachedLink(ShortUrl shortUrl) {
        return new CachedLink(shortUrl.getId(), shortUrl.getOriginalUrl(), shortUrl.getExpiresAt(), shortUrl.isActive());
    }
}
