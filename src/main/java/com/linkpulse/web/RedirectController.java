package com.linkpulse.web;

import com.linkpulse.service.ClickRecorder;
import com.linkpulse.service.LinkService;
import com.linkpulse.service.ResolvedLink;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.Locale;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Redirect")
public class RedirectController {

    private final LinkService links;
    private final ClickRecorder clicks;

    public RedirectController(LinkService links, ClickRecorder clicks) {
        this.links = links;
        this.clicks = clicks;
    }

    /**
     * We answer 302 (temporary) and not 301 (permanent) on purpose: browsers cache a 301 and would
     * stop calling us, so we could not count those clicks or honour expiry.
     * The regex keeps paths like /favicon.ico or /swagger-ui.html away from this method.
     */
    @Operation(summary = "Redirect to the original URL",
            description = "302 redirect. 404 if unknown, 410 if expired. Headers X-Cache and Server-Timing show cache use and server time.")
    @GetMapping("/{code:[A-Za-z0-9_-]+}")
    public ResponseEntity<Void> redirect(
            @PathVariable String code,
            @RequestHeader(value = HttpHeaders.REFERER, required = false) String referer,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {

        long start = System.nanoTime();
        ResolvedLink resolved = links.resolve(code);
        clicks.record(code, referer, userAgent);
        double ms = (System.nanoTime() - start) / 1_000_000.0;

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(resolved.url()))
                .header("X-Cache", resolved.cacheHit() ? "HIT" : "MISS")
                .header("Server-Timing", String.format(Locale.ROOT, "app;dur=%.2f", ms))
                .build();
    }
}
