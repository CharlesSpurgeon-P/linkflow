package com.linkflow.service;

import com.linkflow.dto.url.CachedLink;
import com.linkflow.entity.ShortUrl;
import com.linkflow.exception.LinkUnavailableException;
import com.linkflow.exception.ResourceNotFoundException;
import com.linkflow.mapper.UrlMapper;
import com.linkflow.repository.ShortUrlRepository;
import com.linkflow.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedirectServiceTest {

    private static final String TARGET = "https://example.com/articles/spring-boot";

    @Mock
    private ShortUrlRepository urlRepository;
    @Mock
    private LinkCacheService linkCacheService;

    private RedirectService redirectService;

    @BeforeEach
    void setUp() {
        redirectService = new RedirectService(urlRepository, linkCacheService,
                new UrlMapper(TestFixtures.properties(), TestFixtures.clock()), TestFixtures.clock());
    }

    @Test
    void cacheHitSkipsDatabase() {
        when(linkCacheService.get("abc1234")).thenReturn(Optional.of(new CachedLink(1L, TARGET, null, true)));

        CachedLink link = redirectService.resolve("abc1234");

        assertThat(link.originalUrl()).isEqualTo(TARGET);
        verifyNoInteractions(urlRepository);
    }

    @Test
    void cacheMissLoadsFromDatabaseAndPopulatesCache() {
        ShortUrl shortUrl = TestFixtures.shortUrl(1L, "abc1234", TestFixtures.user(1L));
        when(linkCacheService.get("abc1234")).thenReturn(Optional.empty());
        when(urlRepository.findByShortCode("abc1234")).thenReturn(Optional.of(shortUrl));

        CachedLink link = redirectService.resolve("abc1234");

        assertThat(link.id()).isEqualTo(1L);
        verify(linkCacheService).put(eq("abc1234"), any(CachedLink.class));
    }

    @Test
    void expiredLinkIsRejected() {
        CachedLink expired = new CachedLink(1L, TARGET, TestFixtures.NOW.minusSeconds(1), true);
        when(linkCacheService.get("abc1234")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> redirectService.resolve("abc1234"))
                .isInstanceOf(LinkUnavailableException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void disabledLinkIsRejected() {
        when(linkCacheService.get("abc1234")).thenReturn(Optional.of(new CachedLink(1L, TARGET, null, false)));

        assertThatThrownBy(() -> redirectService.resolve("abc1234"))
                .isInstanceOf(LinkUnavailableException.class)
                .hasMessageContaining("disabled");
    }

    @Test
    void unknownCodeIsNotFound() {
        when(linkCacheService.get("missing")).thenReturn(Optional.empty());
        when(urlRepository.findByShortCode("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> redirectService.resolve("missing")).isInstanceOf(ResourceNotFoundException.class);
    }
}
