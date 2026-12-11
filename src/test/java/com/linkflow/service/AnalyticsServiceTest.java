package com.linkflow.service;

import com.linkflow.dto.analytics.AnalyticsResponse;
import com.linkflow.dto.analytics.DailyClicks;
import com.linkflow.dto.analytics.ReferrerCount;
import com.linkflow.entity.ShortUrl;
import com.linkflow.exception.ResourceNotFoundException;
import com.linkflow.repository.ClickEventRepository;
import com.linkflow.repository.ShortUrlRepository;
import com.linkflow.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private ShortUrlRepository urlRepository;
    @Mock
    private ClickEventRepository clickEventRepository;

    private AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(urlRepository, clickEventRepository, TestFixtures.clock());
    }

    @Test
    void buildsDailySeriesWithZeroFilledGaps() {
        ShortUrl shortUrl = TestFixtures.shortUrl(10L, "abc1234", TestFixtures.user(1L));
        shortUrl.setClickCount(6);
        when(urlRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(shortUrl));
        when(clickEventRepository.countDailyClicks(10L, Instant.parse("2026-12-09T00:00:00Z"))).thenReturn(List.of(
                new Object[]{java.sql.Date.valueOf("2026-12-09"), 4L},
                new Object[]{LocalDate.of(2026, 12, 11), 2L}));
        when(clickEventRepository.countByShortUrlIdAndClickedAtAfter(10L, Instant.parse("2026-12-10T10:00:30Z")))
                .thenReturn(3L);
        when(clickEventRepository.countUniqueVisitors(10L)).thenReturn(5L);
        when(clickEventRepository.findTopReferrers(eq(10L), any(Pageable.class)))
                .thenReturn(Collections.singletonList(new Object[]{"https://google.com", 3L}));

        AnalyticsResponse response = analyticsService.getAnalytics(1L, 10L, 3);

        assertThat(response.totalClicks()).isEqualTo(6);
        assertThat(response.clicksLast24Hours()).isEqualTo(3);
        assertThat(response.uniqueVisitors()).isEqualTo(5);
        assertThat(response.dailyClicks()).containsExactly(
                new DailyClicks(LocalDate.of(2026, 12, 9), 4),
                new DailyClicks(LocalDate.of(2026, 12, 10), 0),
                new DailyClicks(LocalDate.of(2026, 12, 11), 2));
        assertThat(response.topReferrers()).containsExactly(new ReferrerCount("https://google.com", 3));
    }

    @Test
    void rejectsAnalyticsForLinkOwnedByAnotherUser() {
        when(urlRepository.findByIdAndUserId(10L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> analyticsService.getAnalytics(2L, 10L, 7))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
