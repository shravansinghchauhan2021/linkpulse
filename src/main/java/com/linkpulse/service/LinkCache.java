package com.linkpulse.service;

import com.linkpulse.config.AppProperties;
import com.linkpulse.domain.ShortLink;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Redis cache for redirects (cache-aside pattern). If Redis is down we log and fall back to MySQL,
 * so a cache outage makes the service slower but never makes it fail.
 */
@Component
public class LinkCache {

    private static final Logger log = LoggerFactory.getLogger(LinkCache.class);
    private static final String PREFIX = "link:";

    private final StringRedisTemplate redis;
    private final AppProperties props;
    private final Clock clock;

    public LinkCache(StringRedisTemplate redis, AppProperties props, Clock clock) {
        this.redis = redis;
        this.props = props;
        this.clock = clock;
    }

    public Optional<CachedLink> get(String code) {
        if (!props.cacheEnabled()) {
            return Optional.empty();
        }
        try {
            String value = redis.opsForValue().get(PREFIX + code);
            return value == null ? Optional.empty() : Optional.of(CachedLink.decode(value));
        } catch (Exception e) {
            log.warn("Redis read failed for {}: {}", code, e.toString());
            return Optional.empty();
        }
    }

    public void put(ShortLink link) {
        if (!props.cacheEnabled()) {
            return;
        }
        try {
            Duration ttl = props.cacheTtl();
            if (link.getExpiresAt() != null) {
                Duration untilExpiry = Duration.between(clock.instant(), link.getExpiresAt());
                if (untilExpiry.isNegative() || untilExpiry.isZero()) {
                    return;
                }
                if (untilExpiry.compareTo(ttl) < 0) {
                    ttl = untilExpiry; // never cache past the expiry time
                }
            }
            CachedLink cached = new CachedLink(link.getOriginalUrl(), link.getExpiresAt());
            redis.opsForValue().set(PREFIX + link.getCode(), cached.encode(), ttl);
        } catch (Exception e) {
            log.warn("Redis write failed for {}: {}", link.getCode(), e.toString());
        }
    }
}
