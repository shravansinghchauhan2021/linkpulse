package com.linkpulse.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkpulse.config.AppProperties;
import com.linkpulse.config.AppProperties.Bucket;
import com.linkpulse.config.AppProperties.RateLimit;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UrlValidatorTest {

    private final UrlValidator validator = new UrlValidator(new AppProperties(
            "https://lp.example.org", Duration.ofHours(1), true, false,
            new RateLimit(new Bucket(10, 1), new Bucket(10, 1))));

    @Test
    void acceptsHttpAndHttpsAndTrimsSpaces() {
        assertThat(validator.validate("  https://example.com/path?q=1 ")).isEqualTo("https://example.com/path?q=1");
        assertThat(validator.validate("http://example.com")).isEqualTo("http://example.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "ftp://example.com", "javascript:alert(1)", "example.com",
            "https://", "not a url", "mailto:a@b.com"})
    void rejectsBadUrls(String bad) {
        assertThatThrownBy(() -> validator.validate(bad)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> validator.validate(null)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsTooLongUrl() {
        String longUrl = "https://example.com/" + "a".repeat(UrlValidator.MAX_LENGTH);
        assertThatThrownBy(() -> validator.validate(longUrl)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsLinksToItself() {
        assertThatThrownBy(() -> validator.validate("https://lp.example.org/abc123"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("redirect loop");
    }
}
