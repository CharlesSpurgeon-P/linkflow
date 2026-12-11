package com.linkflow.controller;

import com.linkflow.dto.url.CachedLink;
import com.linkflow.service.ClickTrackingService;
import com.linkflow.service.RedirectService;
import com.linkflow.util.RequestUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequiredArgsConstructor
@Tag(name = "Redirect")
public class RedirectController {

    private final RedirectService redirectService;
    private final ClickTrackingService clickTrackingService;

    @GetMapping("/{shortCode:[A-Za-z0-9_-]{3,30}}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode, HttpServletRequest request) {
        CachedLink link = redirectService.resolve(shortCode);
        if (HttpMethod.GET.matches(request.getMethod())) {
            clickTrackingService.recordClick(link.id(), RequestUtils.clickContext(request));
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(link.originalUrl()))
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
