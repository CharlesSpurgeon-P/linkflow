package com.linkflow.dto.analytics;

public record ClickContext(String visitorHash, String referrer, String userAgent) {
}
