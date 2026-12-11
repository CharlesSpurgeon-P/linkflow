package com.linkflow.dto.analytics;

import java.time.LocalDate;

public record DailyClicks(LocalDate date, long clicks) {
}
