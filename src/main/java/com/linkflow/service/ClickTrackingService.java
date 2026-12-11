package com.linkflow.service;

import com.linkflow.dto.analytics.ClickContext;
import com.linkflow.entity.ClickEvent;
import com.linkflow.repository.ClickEventRepository;
import com.linkflow.repository.ShortUrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class ClickTrackingService {

    private static final int MAX_HEADER_LENGTH = 512;

    private final ShortUrlRepository urlRepository;
    private final ClickEventRepository clickEventRepository;
    private final Clock clock;

    @Async
    @Transactional
    public void recordClick(Long shortUrlId, ClickContext context) {
        ClickEvent event = new ClickEvent();
        event.setShortUrl(urlRepository.getReferenceById(shortUrlId));
        event.setClickedAt(Instant.now(clock));
        event.setVisitorHash(context.visitorHash());
        event.setReferrer(truncate(context.referrer()));
        event.setUserAgent(truncate(context.userAgent()));
        clickEventRepository.save(event);
        urlRepository.incrementClickCount(shortUrlId);
    }

    private static String truncate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.length() > MAX_HEADER_LENGTH ? value.substring(0, MAX_HEADER_LENGTH) : value;
    }
}
