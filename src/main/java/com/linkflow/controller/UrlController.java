package com.linkflow.controller;

import com.linkflow.dto.PageResponse;
import com.linkflow.dto.analytics.AnalyticsResponse;
import com.linkflow.dto.url.CreateUrlRequest;
import com.linkflow.dto.url.UpdateUrlRequest;
import com.linkflow.dto.url.UrlResponse;
import com.linkflow.security.AuthenticatedUser;
import com.linkflow.service.AnalyticsService;
import com.linkflow.service.UrlService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/urls")
@RequiredArgsConstructor
@Tag(name = "Short URLs")
@SecurityRequirement(name = "bearerAuth")
public class UrlController {

    private final UrlService urlService;
    private final AnalyticsService analyticsService;

    @PostMapping
    public ResponseEntity<UrlResponse> create(@AuthenticationPrincipal AuthenticatedUser user,
                                              @Valid @RequestBody CreateUrlRequest request) {
        UrlResponse response = urlService.create(user.id(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public PageResponse<UrlResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                          @RequestParam(defaultValue = "0") @Min(0) int page,
                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return urlService.list(user.id(), page, size);
    }

    @GetMapping("/{id}")
    public UrlResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return urlService.get(user.id(), id);
    }

    @PatchMapping("/{id}")
    public UrlResponse update(@AuthenticationPrincipal AuthenticatedUser user,
                              @PathVariable Long id,
                              @Valid @RequestBody UpdateUrlRequest request) {
        return urlService.update(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        urlService.delete(user.id(), id);
    }

    @GetMapping("/{id}/analytics")
    public AnalyticsResponse analytics(@AuthenticationPrincipal AuthenticatedUser user,
                                       @PathVariable Long id,
                                       @RequestParam(defaultValue = "30") @Min(1) @Max(365) int days) {
        return analyticsService.getAnalytics(user.id(), id, days);
    }
}
