package com.linkflow.controller;

import com.linkflow.dto.analytics.ClickContext;
import com.linkflow.dto.url.CachedLink;
import com.linkflow.exception.GlobalExceptionHandler;
import com.linkflow.exception.LinkUnavailableException;
import com.linkflow.exception.ResourceNotFoundException;
import com.linkflow.service.ClickTrackingService;
import com.linkflow.service.RedirectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RedirectControllerTest {

    @Mock
    private RedirectService redirectService;
    @Mock
    private ClickTrackingService clickTrackingService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new RedirectController(redirectService, clickTrackingService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void redirectsWith302AndRecordsClick() throws Exception {
        when(redirectService.resolve("abc1234")).thenReturn(new CachedLink(1L, "https://example.com/page", null, true));

        mockMvc.perform(get("/abc1234").header("Referer", "https://google.com").header("User-Agent", "JUnit"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/page"))
                .andExpect(header().string("Cache-Control", "no-store"));

        ArgumentCaptor<ClickContext> context = ArgumentCaptor.forClass(ClickContext.class);
        verify(clickTrackingService).recordClick(eq(1L), context.capture());
        assertThat(context.getValue().referrer()).isEqualTo("https://google.com");
        assertThat(context.getValue().visitorHash()).hasSize(64);
    }

    @Test
    void expiredLinkReturns410WithoutTracking() throws Exception {
        when(redirectService.resolve("abc1234")).thenThrow(new LinkUnavailableException("This link has expired"));

        mockMvc.perform(get("/abc1234"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message").value("This link has expired"));

        verifyNoInteractions(clickTrackingService);
    }

    @Test
    void unknownLinkReturns404() throws Exception {
        when(redirectService.resolve("missing")).thenThrow(new ResourceNotFoundException("Short link not found"));

        mockMvc.perform(get("/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
