package com.linkflow.util;

import com.linkflow.exception.BadRequestException;
import com.linkflow.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlValidatorTest {

    private final UrlValidator validator = new UrlValidator(TestFixtures.properties());

    @Test
    void acceptsHttpsUrlAndTrimsWhitespace() {
        assertThat(validator.validate("  https://example.com/path?q=1  ")).isEqualTo("https://example.com/path?q=1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://example.com", "javascript:alert(1)", "example.com", "https://", "http://exa mple.com",
            "http://localhost:8080/abc1234"})
    void rejectsInvalidUrls(String url) {
        assertThatThrownBy(() -> validator.validate(url)).isInstanceOf(BadRequestException.class);
    }
}
