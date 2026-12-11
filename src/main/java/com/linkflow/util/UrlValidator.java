package com.linkflow.util;

import com.linkflow.config.AppProperties;
import com.linkflow.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;

@Component
public class UrlValidator {

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    private final String ownHost;

    public UrlValidator(AppProperties properties) {
        this.ownHost = URI.create(properties.baseUrl()).getHost();
    }

    public String validate(String rawUrl) {
        String url = rawUrl.trim();
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException ex) {
            throw new BadRequestException("URL format is invalid");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            throw new BadRequestException("Only http and https URLs are allowed");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BadRequestException("URL must contain a valid host");
        }
        if (host.equalsIgnoreCase(ownHost)) {
            throw new BadRequestException("Shortening LinkFlow URLs is not allowed");
        }
        return url;
    }
}
