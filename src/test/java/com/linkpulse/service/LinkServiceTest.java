package com.linkpulse.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.linkpulse.config.AppProperties;
import com.linkpulse.config.AppProperties.Bucket;
import com.linkpulse.config.AppProperties.RateLimit;
import com.linkpulse.domain.ShortLink;
import com.linkpulse.repo.ShortLinkRepository;
import com.linkpulse.web.dto.CreateLinkRequest;
import com.linkpulse.web.dto.LinkResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class LinkServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock ShortLinkRepository repo;
    @Mock LinkCache cache;
    @Mock CodeGenerator generator;

    private LinkService service;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties("http://localhost:8080/", Duration.ofHours(1), true, false,
                new RateLimit(new Bucket(10, 1), new Bucket(10, 1)));
        service = new LinkService(repo, cache, generator, new UrlValidator(props), props,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createsLinkWithGeneratedCodeAndExpiry() {
        when(generator.next()).thenReturn("abc1234");
        when(repo.existsByCode("abc1234")).thenReturn(false);
        when(repo.saveAndFlush(any(ShortLink.class))).thenAnswer(inv -> inv.getArgument(0));

        LinkResponse res = service.create(new CreateLinkRequest("https://example.com", null, 7));

        assertThat(res.code()).isEqualTo("abc1234");
        assertThat(res.shortUrl()).isEqualTo("http://localhost:8080/abc1234");
        assertThat(res.expiresAt()).isEqualTo(NOW.plusSeconds(7 * 24 * 3600));
    }

    @Test
    void retriesWhenGeneratedCodeAlreadyExists() {
        when(generator.next()).thenReturn("taken01", "free002");
        when(repo.existsByCode("taken01")).thenReturn(true);
        when(repo.existsByCode("free002")).thenReturn(false);
        when(repo.saveAndFlush(any(ShortLink.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(new CreateLinkRequest("https://example.com", null, null)).code())
                .isEqualTo("free002");
    }

    @Test
    void customAliasThatIsTakenGives409() {
        when(repo.existsByCode("promo")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateLinkRequest("https://example.com", "promo", null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void aliasRaceOnInsertAlsoGives409() {
        when(repo.existsByCode("promo")).thenReturn(false);
        when(repo.saveAndFlush(any(ShortLink.class))).thenThrow(new DataIntegrityViolationException("dup"));

        assertThatThrownBy(() -> service.create(new CreateLinkRequest("https://example.com", "promo", null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void reservedAliasIsRejected() {
        assertThatThrownBy(() -> service.create(new CreateLinkRequest("https://example.com", "api", null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void invalidUrlNeverReachesTheDatabase() {
        assertThatThrownBy(() -> service.create(new CreateLinkRequest("ftp://x.com", null, null)))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(repo);
    }

    @Test
    void resolveUsesCacheWhenPresent() {
        when(cache.get("abc")).thenReturn(Optional.of(new CachedLink("https://example.com", null)));

        ResolvedLink r = service.resolve("abc");

        assertThat(r.cacheHit()).isTrue();
        assertThat(r.url()).isEqualTo("https://example.com");
        verifyNoInteractions(repo);
    }

    @Test
    void resolveLoadsFromDatabaseOnMissAndFillsCache() {
        ShortLink link = new ShortLink("abc", "https://example.com", NOW, null);
        when(cache.get("abc")).thenReturn(Optional.empty());
        when(repo.findByCode("abc")).thenReturn(Optional.of(link));

        ResolvedLink r = service.resolve("abc");

        assertThat(r.cacheHit()).isFalse();
        assertThat(r.url()).isEqualTo("https://example.com");
        verify(cache).put(link);
    }

    @Test
    void unknownCodeGives404() {
        when(cache.get("nope")).thenReturn(Optional.empty());
        when(repo.findByCode("nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resolve("nope"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void expiredLinkInDatabaseGives410AndIsNotCached() {
        when(cache.get("old")).thenReturn(Optional.empty());
        when(repo.findByCode("old")).thenReturn(Optional.of(
                new ShortLink("old", "https://example.com", NOW.minusSeconds(100), NOW.minusSeconds(1))));

        assertThatThrownBy(() -> service.resolve("old"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.GONE));
        verify(cache, never()).put(any());
    }

    @Test
    void expiredLinkInCacheGives410() {
        when(cache.get("old")).thenReturn(Optional.of(new CachedLink("https://example.com", NOW.minusSeconds(1))));

        assertThatThrownBy(() -> service.resolve("old"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.GONE));
    }
}
