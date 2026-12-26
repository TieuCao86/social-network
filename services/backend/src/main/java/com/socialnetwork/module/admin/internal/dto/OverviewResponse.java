package com.socialnetwork.module.admin.internal.dto;

import java.time.LocalDate;
import java.util.List;

public record OverviewResponse(Counts counts, List<DailyPoint> daily) {

    public record Counts(
            long usersTotal, long usersNewToday, long usersNew7d, long usersBanned,
            long dau, long wau, long mau,
            long postsTotal, long postsToday,
            long commentsTotal, long commentsToday,
            long messagesTotal, long messagesToday,
            long storiesActive, long reportsOpen
    ) {}

    /** 1 ngày (giờ Việt Nam) */
    public record DailyPoint(LocalDate day, long newUsers, long posts, long messages, long activeUsers) {}
}
