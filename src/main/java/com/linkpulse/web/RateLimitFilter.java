package com.linkpulse.web;

import com.linkpulse.config.AppProperties;
import com.linkpulse.config.AppProperties.Bucket;
import com.linkpulse.service.RateLimiter;
import com.linkpulse.service.RateLimiter.Decision;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs before every controller. Each client IP gets its own token bucket: one for the /api endpoints
 * and a bigger one for redirects. When the bucket is empty we answer 429 Too Many Requests.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiter limiter;
    private final AppProperties props;

    public RateLimitFilter(RateLimiter limiter, AppProperties props) {
        this.limiter = limiter;
        this.props = props;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/swagger-ui") || path.startsWith("/v3/")
                || path.startsWith("/actuator") || path.equals("/favicon.ico") || path.equals("/error");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean api = request.getRequestURI().startsWith("/api/");
        Bucket bucket = api ? props.rateLimit().api() : props.rateLimit().redirect();
        String key = "rl:" + (api ? "api:" : "redirect:") + clientIp(request);

        Decision decision = limiter.tryAcquire(key, bucket.capacity(), bucket.refillPerSecond());
        if (decision.remaining() >= 0) {
            response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remaining()));
        }
        if (decision.allowed()) {
            chain.doFilter(request, response);
            return;
        }

        long retrySeconds = Math.max(1, (long) Math.ceil(decision.retryAfterMs() / 1000.0));
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(retrySeconds));
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"title\":\"Too Many Requests\",\"status\":429,"
                + "\"detail\":\"Rate limit exceeded. Retry after " + retrySeconds + " second(s).\"}");
    }

    /**
     * Behind a proxy (Render, nginx) the real client IP is in X-Forwarded-For. We only trust that header
     * when configured, because otherwise any caller could fake it to dodge the limit.
     */
    private String clientIp(HttpServletRequest request) {
        if (props.trustForwardedHeaders()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
        }
        return request.getRemoteAddr();
    }
}
