package com.linkpulse.service;

import com.linkpulse.domain.ClickEvent;
import com.linkpulse.repo.ClickEventRepository;
import java.net.URI;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Saves click analytics on a background thread so the redirect response is never delayed. */
@Service
public class ClickRecorder {

    private static final Logger log = LoggerFactory.getLogger(ClickRecorder.class);

    private final ClickEventRepository clicks;
    private final Clock clock;

    public ClickRecorder(ClickEventRepository clicks, Clock clock) {
        this.clicks = clicks;
        this.clock = clock;
    }

    @Async("clickExecutor")
    public void record(String code, String referrer, String userAgent) {
        try {
            clicks.save(new ClickEvent(code, clock.instant(), normalizeReferrer(referrer), truncate(userAgent, 255)));
        } catch (Exception e) {
            log.warn("Could not record click for {}: {}", code, e.toString());
        }
    }

    /** "https://news.ycombinator.com/item?id=1" becomes "news.ycombinator.com"; no referrer becomes "direct". */
    public static String normalizeReferrer(String referrer) {
        if (referrer == null || referrer.isBlank()) {
            return "direct";
        }
        try {
            String host = URI.create(referrer.trim()).getHost();
            return host == null ? "direct" : truncate(host.toLowerCase(), 255);
        } catch (IllegalArgumentException e) {
            return "direct";
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
