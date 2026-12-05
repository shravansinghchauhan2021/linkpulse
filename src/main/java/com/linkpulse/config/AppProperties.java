package com.linkpulse.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed view of the "linkpulse.*" settings in application.yml. */
@ConfigurationProperties(prefix = "linkpulse")
public record AppProperties(
        String baseUrl,
        Duration cacheTtl,
        boolean cacheEnabled,
        boolean trustForwardedHeaders,
        RateLimit rateLimit) {

    public record RateLimit(Bucket api, Bucket redirect) {}

    /** Token bucket: holds up to "capacity" tokens and refills "refillPerSecond" tokens every second. */
    public record Bucket(int capacity, double refillPerSecond) {}
}
