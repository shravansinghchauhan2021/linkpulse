package com.linkpulse.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CachedLinkAndReferrerTest {

    @Test
    void encodeDecodeRoundTripWithExpiry() {
        Instant expiry = Instant.parse("2030-01-01T00:00:00Z");
        CachedLink decoded = CachedLink.decode(new CachedLink("https://a.com/x?y=1|2", expiry).encode());
        assertThat(decoded.url()).isEqualTo("https://a.com/x?y=1|2");
        assertThat(decoded.expiresAt()).isEqualTo(expiry);
    }

    @Test
    void encodeDecodeRoundTripWithoutExpiry() {
        CachedLink decoded = CachedLink.decode(new CachedLink("https://a.com", null).encode());
        assertThat(decoded.expiresAt()).isNull();
        assertThat(decoded.isExpired(Instant.now())).isFalse();
    }

    @Test
    void expiredWhenTimeHasPassed() {
        CachedLink link = new CachedLink("https://a.com", Instant.parse("2020-01-01T00:00:00Z"));
        assertThat(link.isExpired(Instant.parse("2021-01-01T00:00:00Z"))).isTrue();
    }

    @Test
    void referrerIsReducedToHost() {
        assertThat(ClickRecorder.normalizeReferrer("https://News.YCombinator.com/item?id=1")).isEqualTo("news.ycombinator.com");
        assertThat(ClickRecorder.normalizeReferrer(null)).isEqualTo("direct");
        assertThat(ClickRecorder.normalizeReferrer("  ")).isEqualTo("direct");
        assertThat(ClickRecorder.normalizeReferrer("not a url ^^")).isEqualTo("direct");
    }
}
