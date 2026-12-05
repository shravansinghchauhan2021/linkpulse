package com.linkpulse.service;

import com.linkpulse.config.AppProperties;
import com.linkpulse.domain.ShortLink;
import com.linkpulse.repo.ShortLinkRepository;
import com.linkpulse.web.dto.CreateLinkRequest;
import com.linkpulse.web.dto.LinkResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class LinkService {

    private static final int MAX_CODE_ATTEMPTS = 5;
    /** Paths that already mean something in the app, so they cannot be used as aliases. */
    private static final Set<String> RESERVED = Set.of("api", "swagger-ui", "v3", "actuator", "health", "error");

    private final ShortLinkRepository links;
    private final LinkCache cache;
    private final CodeGenerator generator;
    private final UrlValidator validator;
    private final AppProperties props;
    private final Clock clock;

    public LinkService(ShortLinkRepository links, LinkCache cache, CodeGenerator generator,
                       UrlValidator validator, AppProperties props, Clock clock) {
        this.links = links;
        this.cache = cache;
        this.generator = generator;
        this.validator = validator;
        this.props = props;
        this.clock = clock;
    }

    public LinkResponse create(CreateLinkRequest request) {
        String url = validator.validate(request.url());
        Instant now = clock.instant();
        Instant expiresAt = request.expiresInDays() == null ? null : now.plus(request.expiresInDays(), ChronoUnit.DAYS);

        ShortLink saved;
        if (request.alias() != null && !request.alias().isBlank()) {
            saved = saveWithAlias(request.alias(), url, now, expiresAt);
        } else {
            saved = saveWithGeneratedCode(url, now, expiresAt);
        }
        return toResponse(saved);
    }

    /** Called on every redirect. Redis first, MySQL only on a miss. */
    public ResolvedLink resolve(String code) {
        Instant now = clock.instant();

        Optional<CachedLink> cached = cache.get(code);
        if (cached.isPresent()) {
            if (cached.get().isExpired(now)) {
                throw ApiException.gone(code);
            }
            return new ResolvedLink(cached.get().url(), true);
        }

        ShortLink link = links.findByCode(code).orElseThrow(() -> ApiException.notFound(code));
        if (link.isExpired(now)) {
            throw ApiException.gone(code);
        }
        cache.put(link);
        return new ResolvedLink(link.getOriginalUrl(), false);
    }

    public LinkResponse get(String code) {
        return toResponse(links.findByCode(code).orElseThrow(() -> ApiException.notFound(code)));
    }

    private ShortLink saveWithAlias(String alias, String url, Instant now, Instant expiresAt) {
        if (RESERVED.contains(alias.toLowerCase())) {
            throw ApiException.badRequest("alias '" + alias + "' is reserved");
        }
        if (links.existsByCode(alias)) {
            throw ApiException.conflict("alias '" + alias + "' is already taken");
        }
        try {
            return links.saveAndFlush(new ShortLink(alias, url, now, expiresAt));
        } catch (DataIntegrityViolationException e) {
            // someone else took it between our check and our insert
            throw ApiException.conflict("alias '" + alias + "' is already taken");
        }
    }

    private ShortLink saveWithGeneratedCode(String url, Instant now, Instant expiresAt) {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = generator.next();
            if (links.existsByCode(code)) {
                continue;
            }
            try {
                return links.saveAndFlush(new ShortLink(code, url, now, expiresAt));
            } catch (DataIntegrityViolationException e) {
                // unique-key collision, try another code
            }
        }
        throw new IllegalStateException("Could not generate a unique short code");
    }

    private LinkResponse toResponse(ShortLink link) {
        String base = props.baseUrl().endsWith("/")
                ? props.baseUrl().substring(0, props.baseUrl().length() - 1)
                : props.baseUrl();
        return new LinkResponse(link.getCode(), base + "/" + link.getCode(),
                link.getOriginalUrl(), link.getCreatedAt(), link.getExpiresAt());
    }
}
