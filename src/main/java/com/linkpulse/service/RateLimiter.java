package com.linkpulse.service;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * Token-bucket rate limiter. The whole check-and-take-a-token step runs as one Lua script inside Redis,
 * so it is atomic: two servers can never both take the last token.
 */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> SCRIPT =
            RedisScript.of(new ClassPathResource("scripts/token_bucket.lua"), List.class);

    public record Decision(boolean allowed, long remaining, long retryAfterMs) {}

    private final StringRedisTemplate redis;

    public RateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public Decision tryAcquire(String key, int capacity, double refillPerSecond) {
        try {
            List<?> result = redis.execute(SCRIPT, List.of(key),
                    String.valueOf(capacity), String.valueOf(refillPerSecond));
            if (result == null || result.size() < 3) {
                return new Decision(true, -1, 0);
            }
            boolean allowed = ((Number) result.get(0)).longValue() == 1L;
            return new Decision(allowed, ((Number) result.get(1)).longValue(), ((Number) result.get(2)).longValue());
        } catch (Exception e) {
            // Fail open: if Redis is down we would rather serve traffic than block everyone.
            log.warn("Rate limiter unavailable, allowing request: {}", e.toString());
            return new Decision(true, -1, 0);
        }
    }
}
