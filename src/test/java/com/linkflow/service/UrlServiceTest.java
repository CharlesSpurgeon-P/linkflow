package com.linkflow.service;

import com.linkflow.config.AppProperties;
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
import com.linkflow.support.TestFixtures;
import com.linkflow.util.ShortCodeGenerator;
import com.linkflow.util.UrlValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    private static final String LONG_URL = "https://example.com/articles/spring-boot";

    @Mock
    private ShortUrlRepository urlRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ShortCodeGenerator shortCodeGenerator;
    @Mock
    private LinkCacheService linkCacheService;

    private UrlService urlService;
    private User owner;

    @BeforeEach
    void setUp() {
        AppProperties properties = TestFixtures.properties();
        Clock clock = TestFixtures.clock();
        urlService = new UrlService(urlRepository, userRepository, shortCodeGenerator,
                new UrlValidator(properties), linkCacheService, new UrlMapper(properties, clock), properties);
        owner = TestFixtures.user(1L);
    }

    @Test
    void createGeneratesShortCode() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(shortCodeGenerator.generate()).thenReturn("aB3xY9z");
        when(urlRepository.existsByShortCode("aB3xY9z")).thenReturn(false);
        when(urlRepository.saveAndFlush(any(ShortUrl.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));

        UrlResponse response = urlService.create(1L, new CreateUrlRequest(LONG_URL, null, null));

        assertThat(response.shortCode()).isEqualTo("aB3xY9z");
        assertThat(response.shortUrl()).isEqualTo("http://localhost:8080/aB3xY9z");
        assertThat(response.customAlias()).isFalse();
        assertThat(response.clickCount()).isZero();
    }

    @Test
    void createRetriesWhenGeneratedCodeAlreadyExists() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(shortCodeGenerator.generate()).thenReturn("taken01", "free001");
        when(urlRepository.existsByShortCode("taken01")).thenReturn(true);
        when(urlRepository.existsByShortCode("free001")).thenReturn(false);
        when(urlRepository.saveAndFlush(any(ShortUrl.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));

        UrlResponse response = urlService.create(1L, new CreateUrlRequest(LONG_URL, null, null));

        assertThat(response.shortCode()).isEqualTo("free001");
        verify(shortCodeGenerator, times(2)).generate();
    }

    @Test
    void createRetriesWhenConcurrentInsertCollides() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(shortCodeGenerator.generate()).thenReturn("race001", "race002");
        when(urlRepository.existsByShortCode(any())).thenReturn(false);
        when(urlRepository.saveAndFlush(any(ShortUrl.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"))
                .thenAnswer(invocation -> withId(invocation.getArgument(0)));

        UrlResponse response = urlService.create(1L, new CreateUrlRequest(LONG_URL, null, null));

        assertThat(response.shortCode()).isEqualTo("race002");
    }

    @Test
    void createFailsAfterMaxAttempts() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(shortCodeGenerator.generate()).thenReturn("sameone");
        when(urlRepository.existsByShortCode("sameone")).thenReturn(true);

        assertThatThrownBy(() -> urlService.create(1L, new CreateUrlRequest(LONG_URL, null, null)))
                .isInstanceOf(IllegalStateException.class);
        verify(shortCodeGenerator, times(5)).generate();
    }

    @Test
    void createWithCustomAlias() {
        when(urlRepository.existsByShortCode("my-link")).thenReturn(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(urlRepository.saveAndFlush(any(ShortUrl.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));

        UrlResponse response = urlService.create(1L, new CreateUrlRequest(LONG_URL, "my-link", null));

        assertThat(response.shortCode()).isEqualTo("my-link");
        assertThat(response.customAlias()).isTrue();
        verify(shortCodeGenerator, never()).generate();
    }

    @Test
    void createRejectsTakenAlias() {
        when(urlRepository.existsByShortCode("my-link")).thenReturn(true);

        assertThatThrownBy(() -> urlService.create(1L, new CreateUrlRequest(LONG_URL, "my-link", null)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(urlRepository, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsReservedAlias() {
        assertThatThrownBy(() -> urlService.create(1L, new CreateUrlRequest(LONG_URL, "API", null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("reserved");
    }

    @Test
    void createRejectsUnsupportedScheme() {
        assertThatThrownBy(() -> urlService.create(1L, new CreateUrlRequest("ftp://files.example.com", null, null)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void getRejectsLinkOwnedByAnotherUser() {
        when(urlRepository.findByIdAndUserId(10L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> urlService.get(2L, 10L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateAliasEvictsOldAndNewCacheEntries() {
        ShortUrl existing = TestFixtures.shortUrl(10L, "old1234", owner);
        when(urlRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(existing));
        when(urlRepository.existsByShortCode("new-alias")).thenReturn(false);
        when(urlRepository.saveAndFlush(existing)).thenReturn(existing);

        UrlResponse response = urlService.update(1L, 10L, new UpdateUrlRequest("new-alias", null, null, false));

        assertThat(response.shortCode()).isEqualTo("new-alias");
        assertThat(response.active()).isFalse();
        verify(linkCacheService).evictAfterCommit("old1234", "new-alias");
    }

    @Test
    void deleteRemovesLinkAndEvictsCache() {
        ShortUrl existing = TestFixtures.shortUrl(10L, "abc1234", owner);
        when(urlRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(existing));

        urlService.delete(1L, 10L);

        verify(urlRepository).delete(existing);
        verify(linkCacheService).evictAfterCommit("abc1234");
    }

    private ShortUrl withId(ShortUrl shortUrl) {
        shortUrl.setId(10L);
        return shortUrl;
    }
}
