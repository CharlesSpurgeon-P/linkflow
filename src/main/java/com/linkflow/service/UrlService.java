package com.linkflow.service;

import com.linkflow.config.AppProperties;
import com.linkflow.dto.PageResponse;
import com.linkflow.dto.url.CreateUrlRequest;
import com.linkflow.dto.url.UpdateUrlRequest;
import com.linkflow.dto.url.UrlResponse;
import com.linkflow.entity.ShortUrl;
import com.linkflow.entity.User;
import com.linkflow.exception.BadRequestException;
import com.linkflow.exception.DuplicateResourceException;
import com.linkflow.exception.ResourceNotFoundException;
import com.linkflow.mapper.UrlMapper;
import com.linkflow.repository.ShortUrlRepository;
import com.linkflow.repository.UserRepository;
import com.linkflow.util.ShortCodeGenerator;
import com.linkflow.util.UrlValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class UrlService {

    private static final Set<String> RESERVED_ALIASES = Set.of(
            "api", "actuator", "swagger-ui", "v3", "error", "login", "register", "admin", "health", "docs");
    private static final int MAX_PAGE_SIZE = 100;

    private final ShortUrlRepository urlRepository;
    private final UserRepository userRepository;
    private final ShortCodeGenerator shortCodeGenerator;
    private final UrlValidator urlValidator;
    private final LinkCacheService linkCacheService;
    private final UrlMapper urlMapper;
    private final AppProperties properties;

    public UrlResponse create(Long userId, CreateUrlRequest request) {
        String originalUrl = urlValidator.validate(request.url());
        String alias = request.customAlias();
        if (alias != null) {
            ensureAliasAvailable(alias);
        }
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        ShortUrl saved = alias != null
                ? saveWithAlias(owner, originalUrl, alias, request.expiresAt())
                : saveWithGeneratedCode(owner, originalUrl, request.expiresAt());
        return urlMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<UrlResponse> list(Long userId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(urlRepository.findByUserId(userId, pageable).map(urlMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public UrlResponse get(Long userId, Long id) {
        return urlMapper.toResponse(findOwned(userId, id));
    }

    @Transactional
    public UrlResponse update(Long userId, Long id, UpdateUrlRequest request) {
        ShortUrl shortUrl = findOwned(userId, id);
        String previousCode = shortUrl.getShortCode();

        String alias = request.customAlias();
        if (alias != null && !alias.equals(previousCode)) {
            ensureAliasAvailable(alias);
            shortUrl.setShortCode(alias);
            shortUrl.setCustomAlias(true);
        }
        if (Boolean.TRUE.equals(request.removeExpiration())) {
            shortUrl.setExpiresAt(null);
        } else if (request.expiresAt() != null) {
            shortUrl.setExpiresAt(request.expiresAt());
        }
        if (request.active() != null) {
            shortUrl.setActive(request.active());
        }

        ShortUrl saved;
        try {
            saved = urlRepository.saveAndFlush(shortUrl);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Alias '" + alias + "' is already taken");
        }
        linkCacheService.evictAfterCommit(previousCode, saved.getShortCode());
        return urlMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        ShortUrl shortUrl = findOwned(userId, id);
        urlRepository.delete(shortUrl);
        linkCacheService.evictAfterCommit(shortUrl.getShortCode());
    }

    private ShortUrl saveWithAlias(User owner, String originalUrl, String alias, Instant expiresAt) {
        try {
            return urlRepository.saveAndFlush(newShortUrl(owner, originalUrl, alias, true, expiresAt));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Alias '" + alias + "' is already taken");
        }
    }

    private ShortUrl saveWithGeneratedCode(User owner, String originalUrl, Instant expiresAt) {
        int maxAttempts = properties.shortCode().maxAttempts();
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            String code = shortCodeGenerator.generate();
            if (urlRepository.existsByShortCode(code)) {
                continue;
            }
            try {
                return urlRepository.saveAndFlush(newShortUrl(owner, originalUrl, code, false, expiresAt));
            } catch (DataIntegrityViolationException ex) {
                log.warn("Short code collision on insert for {} (attempt {}/{})", code, attempt, maxAttempts);
            }
        }
        throw new IllegalStateException("Unable to generate a unique short code");
    }

    private ShortUrl newShortUrl(User owner, String originalUrl, String code, boolean customAlias, Instant expiresAt) {
        ShortUrl shortUrl = new ShortUrl();
        shortUrl.setUser(owner);
        shortUrl.setOriginalUrl(originalUrl);
        shortUrl.setShortCode(code);
        shortUrl.setCustomAlias(customAlias);
        shortUrl.setExpiresAt(expiresAt);
        shortUrl.setActive(true);
        return shortUrl;
    }

    private void ensureAliasAvailable(String alias) {
        if (RESERVED_ALIASES.contains(alias.toLowerCase(Locale.ROOT))) {
            throw new BadRequestException("Alias '" + alias + "' is reserved");
        }
        if (urlRepository.existsByShortCode(alias)) {
            throw new DuplicateResourceException("Alias '" + alias + "' is already taken");
        }
    }

    private ShortUrl findOwned(Long userId, Long id) {
        return urlRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL not found"));
    }
}
