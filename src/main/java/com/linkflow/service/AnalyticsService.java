package com.linkflow.service;

import com.linkflow.dto.analytics.AnalyticsResponse;
import com.linkflow.dto.analytics.DailyClicks;
import com.linkflow.dto.analytics.ReferrerCount;
import com.linkflow.entity.ShortUrl;
import com.linkflow.exception.ResourceNotFoundException;
import com.linkflow.repository.ClickEventRepository;
import com.linkflow.repository.ShortUrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private static final int TOP_REFERRERS = 5;

    private final ShortUrlRepository urlRepository;
    private final ClickEventRepository clickEventRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AnalyticsResponse getAnalytics(Long userId, Long urlId, int days) {
        ShortUrl shortUrl = urlRepository.findByIdAndUserId(urlId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL not found"));

        Instant now = Instant.now(clock);
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        LocalDate startDate = today.minusDays(days - 1L);
        Instant from = startDate.atStartOfDay(ZoneOffset.UTC).toInstant();

        Map<LocalDate, Long> clicksByDay = new HashMap<>();
        for (Object[] row : clickEventRepository.countDailyClicks(urlId, from)) {
            clicksByDay.put(toLocalDate(row[0]), ((Number) row[1]).longValue());
        }
        List<DailyClicks> dailyClicks = startDate.datesUntil(today.plusDays(1))
                .map(date -> new DailyClicks(date, clicksByDay.getOrDefault(date, 0L)))
                .toList();

        List<ReferrerCount> topReferrers = clickEventRepository
                .findTopReferrers(urlId, PageRequest.of(0, TOP_REFERRERS)).stream()
                .map(row -> new ReferrerCount((String) row[0], ((Number) row[1]).longValue()))
                .toList();

        return new AnalyticsResponse(
                shortUrl.getId(),
                shortUrl.getShortCode(),
                shortUrl.getClickCount(),
                clickEventRepository.countByShortUrlIdAndClickedAtAfter(urlId, now.minus(Duration.ofHours(24))),
                clickEventRepository.countUniqueVisitors(urlId),
                dailyClicks,
                topReferrers);
    }

    private static LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate date) {
            return date;
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }
}
