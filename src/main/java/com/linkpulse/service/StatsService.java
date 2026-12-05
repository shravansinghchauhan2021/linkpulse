package com.linkpulse.service;

import com.linkpulse.repo.ClickEventRepository;
import com.linkpulse.repo.ShortLinkRepository;
import com.linkpulse.web.dto.StatsResponse;
import com.linkpulse.web.dto.StatsResponse.DayClicks;
import com.linkpulse.web.dto.StatsResponse.ReferrerClicks;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class StatsService {

    private static final int DAYS = 30;
    private static final int TOP_REFERRERS = 5;

    private final ShortLinkRepository links;
    private final ClickEventRepository clicks;
    private final Clock clock;

    public StatsService(ShortLinkRepository links, ClickEventRepository clicks, Clock clock) {
        this.links = links;
        this.clicks = clicks;
        this.clock = clock;
    }

    public StatsResponse stats(String code) {
        if (!links.existsByCode(code)) {
            throw ApiException.notFound(code);
        }
        long total = clicks.countByCode(code);

        List<DayClicks> byDay = clicks.countByDay(code, clock.instant().minus(DAYS, ChronoUnit.DAYS)).stream()
                .map(row -> new DayClicks(toLocalDate(row[0]), ((Number) row[1]).longValue()))
                .toList();

        List<ReferrerClicks> top = clicks.topReferrers(code, PageRequest.of(0, TOP_REFERRERS)).stream()
                .map(row -> new ReferrerClicks(row[0] == null ? "direct" : row[0].toString(), ((Number) row[1]).longValue()))
                .toList();

        return new StatsResponse(code, total, byDay, top);
    }

    /** MySQL DATE may arrive as java.sql.Date or LocalDate depending on the driver, so accept both. */
    private static LocalDate toLocalDate(Object value) {
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        if (value instanceof LocalDate d) {
            return d;
        }
        return LocalDate.parse(value.toString());
    }
}
