package com.linkflow.security;

import com.linkflow.config.AppProperties;
import com.linkflow.util.RequestUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.regex.Pattern;

public class RateLimitFilter extends OncePerRequestFilter {

    private static final Pattern SHORT_CODE_PATH = Pattern.compile("^/[A-Za-z0-9_-]{3,30}$");

    private final RateLimiter rateLimiter;
    private final AppProperties.RateLimit settings;
    private final SecurityErrorHandler errorHandler;

    public RateLimitFilter(RateLimiter rateLimiter, AppProperties.RateLimit settings, SecurityErrorHandler errorHandler) {
        this.rateLimiter = rateLimiter;
        this.settings = settings;
        this.errorHandler = errorHandler;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Optional<Policy> policy = settings.enabled() ? resolvePolicy(request) : Optional.empty();
        if (policy.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        RateLimitResult result = rateLimiter.tryConsume(policy.get().key(), policy.get().limit(), settings.window());
        response.setHeader("X-RateLimit-Limit", String.valueOf(result.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.remaining()));

        if (!result.allowed()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(result.retryAfterSeconds()));
            errorHandler.write(response, HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded. Try again later.", request.getRequestURI());
            return;
        }
        filterChain.doFilter(request, response);
    }

    private Optional<Policy> resolvePolicy(HttpServletRequest request) {
        String path = request.getRequestURI();
        String ip = RequestUtils.clientIp(request);
        if (path.startsWith("/api/auth/")) {
            return Optional.of(new Policy("auth:" + ip, settings.authLimit()));
        }
        if (path.startsWith("/api/")) {
            return Optional.of(new Policy("api:" + principalKey(ip), settings.apiLimit()));
        }
        if (HttpMethod.GET.matches(request.getMethod()) && SHORT_CODE_PATH.matcher(path).matches()) {
            return Optional.of(new Policy("redirect:" + ip, settings.redirectLimit()));
        }
        return Optional.empty();
    }

    private String principalKey(String ip) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return "user:" + user.id();
        }
        return "ip:" + ip;
    }

    private record Policy(String key, int limit) {
    }
}
