package com.linkflow.util;

import com.linkflow.dto.analytics.ClickContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

public final class RequestUtils {

    private static final String FORWARDED_FOR = "X-Forwarded-For";

    private RequestUtils() {
    }

    public static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader(FORWARDED_FOR);
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public static ClickContext clickContext(HttpServletRequest request) {
        String userAgent = request.getHeader(HttpHeaders.USER_AGENT);
        String visitorHash = HashUtils.sha256(clientIp(request) + "|" + (userAgent == null ? "" : userAgent));
        return new ClickContext(visitorHash, request.getHeader(HttpHeaders.REFERER), userAgent);
    }
}
