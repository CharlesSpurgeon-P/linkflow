package com.linkflow.service;

import com.linkflow.dto.url.CachedLink;
import com.linkflow.exception.LinkUnavailableException;
import com.linkflow.exception.ResourceNotFoundException;
import com.linkflow.mapper.UrlMapper;
import com.linkflow.repository.ShortUrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class RedirectService {

    private final ShortUrlRepository urlRepository;
    private final LinkCacheService linkCacheService;
    private final UrlMapper urlMapper;
    private final Clock clock;

    public CachedLink resolve(String shortCode) {
        CachedLink link = linkCacheService.get(shortCode).orElseGet(() -> loadAndCache(shortCode));
        if (!link.active()) {
            throw new LinkUnavailableException("This link has been disabled");
        }
        if (link.expiresAt() != null && !link.expiresAt().isAfter(Instant.now(clock))) {
            throw new LinkUnavailableException("This link has expired");
        }
        return link;
    }

    private CachedLink loadAndCache(String shortCode) {
        CachedLink link = urlRepository.findByShortCode(shortCode)
                .map(urlMapper::toCachedLink)
                .orElseThrow(() -> new ResourceNotFoundException("Short link not found"));
        linkCacheService.put(shortCode, link);
        return link;
    }
}
