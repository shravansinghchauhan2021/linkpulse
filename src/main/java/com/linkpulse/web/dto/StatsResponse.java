package com.linkpulse.web.dto;

import java.time.LocalDate;
import java.util.List;

public record StatsResponse(
        String code,
        long totalClicks,
        List<DayClicks> clicksByDay,
        List<ReferrerClicks> topReferrers) {

    public record DayClicks(LocalDate date, long clicks) {}

    public record ReferrerClicks(String referrer, long clicks) {}
}
