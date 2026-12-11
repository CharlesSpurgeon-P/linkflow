package com.linkflow.dto.analytics;

import java.util.List;

public record AnalyticsResponse(
        Long urlId,
        String shortCode,
        long totalClicks,
        long clicksLast24Hours,
        long uniqueVisitors,
        List<DailyClicks> dailyClicks,
        List<ReferrerCount> topReferrers
) {
}
