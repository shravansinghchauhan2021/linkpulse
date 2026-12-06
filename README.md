# LinkPulse

[![CI](https://github.com/shravansinghchauhan2021/linkpulse/actions/workflows/ci.yml/badge.svg)](https://github.com/shravansinghchauhan2021/linkpulse/actions/workflows/ci.yml)

A URL shortener backend built with **Java 21, Spring Boot 3, MySQL and Redis**: short links with custom aliases and expiry, Redis cache-aside redirects, a Redis token-bucket rate limiter, and asynchronous click analytics.

## Live demo
- API docs and playground: https://linkpulse-je0c.onrender.com (opens Swagger UI)
- Runs on Render (free plan, Singapore) with TiDB Cloud (MySQL-compatible) and Upstash Redis. The free plan sleeps after 15 minutes without traffic, so the first request can take about a minute.
- Try it: create a link with `POST /api/v1/links`, open the returned `shortUrl`, then read `GET /api/v1/links/{code}/stats`.
- The load-test numbers below were measured locally (everything on one laptop), not on this deployment.

## Features
- `POST /api/v1/links` creates a short link (random Base62 code or custom alias, optional expiry)
- `GET /{code}` redirects with HTTP 302 (404 unknown, 410 expired). Response headers `X-Cache` (HIT/MISS) and `Server-Timing` expose cache use and server time
- `GET /api/v1/links/{code}/stats` returns total clicks, clicks per day (30 days) and top referrers
- Per-IP **token-bucket rate limiting** in Redis (atomic Lua script), `429` + `Retry-After`
- Click analytics saved on a **background thread pool** so redirects are never delayed
- Redis outage never breaks the service: cache and limiter fail open, MySQL stays the source of truth
- Schema managed by **Flyway** migrations, validation with Bean Validation, errors as RFC 7807 problem details
- **OpenAPI / Swagger UI** at `/swagger-ui.html`, Postman collection in `postman/`

## Architecture
```
client -> RateLimitFilter (Redis token bucket)
       -> RedirectController -> LinkService -> Redis cache --miss--> MySQL
                              -> ClickRecorder (@Async) -> MySQL click_events
       -> LinkController     -> LinkService / StatsService -> MySQL
```

## Run locally
Requires JDK 21 and Docker.
```
docker compose up -d mysql redis
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```
Open http://localhost:8080/swagger-ui.html

## Tests
```
./mvnw verify                   # unit + integration tests (Testcontainers start real MySQL and Redis) + JaCoCo report
```
Coverage report: `target/site/jacoco/index.html`.

## Load test
```
cd loadtest
node load.js --url http://localhost:8080 --duration 15 --concurrency 50
```
Set `REDIRECT_RATE_CAPACITY` and `REDIRECT_RATE_REFILL` high first, otherwise the rate limiter will (correctly) answer 429. Run with `CACHE_ENABLED=false` to measure the effect of the Redis cache.

## Load test results
Single laptop, load generator + app + MySQL 8.4 + Redis 7 all on the same machine (Docker), 50 concurrent connections, 15 s, redirect endpoint. Rate limits raised for the test.

| | Cache OFF (MySQL on every redirect) | Cache ON (Redis) | Change |
|---|---|---|---|
| Server-side average | 4.05 ms | 1.24 ms | -69% |
| Server-side p50 | 2.64 ms | 0.76 ms | -71% |
| Server-side p95 | 10.86 ms | 2.19 ms | -80% |
| Throughput | 2,100 req/s | 2,197 req/s | about the same (load generator was the limit) |

Server-side time is read from the `Server-Timing` response header, so network time is excluded. Test coverage: 89% of instructions / 86% of lines (JaCoCo).

## Configuration (environment variables)
`DB_URL`, `DB_USER`, `DB_PASSWORD`, `REDIS_HOST`, `REDIS_PORT`, `BASE_URL`, `CACHE_ENABLED`, `TRUST_FORWARDED_HEADERS`, `API_RATE_CAPACITY`, `API_RATE_REFILL`, `REDIRECT_RATE_CAPACITY`, `REDIRECT_RATE_REFILL`.
