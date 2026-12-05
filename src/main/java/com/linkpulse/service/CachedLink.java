package com.linkpulse.service;

import java.time.Instant;

/**
 * What we keep in Redis for one short code. Stored as the plain string "expiryEpochMillis|url"
 * (expiry is 0 when the link never expires), which is small and fast to parse.
 */
public record CachedLink(String url, Instant expiresAt) {

    public String encode() {
        long expiry = expiresAt == null ? 0L : expiresAt.toEpochMilli();
        return expiry + "|" + url;
    }

    public static CachedLink decode(String value) {
        int sep = value.indexOf('|');
        long expiry = Long.parseLong(value.substring(0, sep));
        return new CachedLink(value.substring(sep + 1), expiry == 0L ? null : Instant.ofEpochMilli(expiry));
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }
}
