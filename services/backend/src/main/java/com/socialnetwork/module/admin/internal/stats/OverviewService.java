package com.socialnetwork.module.admin.internal.stats;

import com.socialnetwork.module.admin.internal.dto.OverviewResponse;
import com.socialnetwork.module.admin.internal.monitoring.MetricsRecorder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Số liệu tổng quan. Đọc thẳng bảng của các module khác bằng SQL chỉ-đọc (Postgres).
 * Mốc "hôm nay" tính theo giờ Việt Nam.
 */
@Service
@RequiredArgsConstructor
public class OverviewService {

    static final int DAYS = 30;

    private final JdbcTemplate jdbc;
    private final MetricsRecorder recorder;

    public OverviewResponse overview() {
        LocalDate today = LocalDate.now(MetricsRecorder.VN);
        Instant todayStart = startOf(today);
        Instant weekStart = startOf(today.minusDays(6));
        LocalDate from = today.minusDays(DAYS - 1);
        Instant fromStart = startOf(from);

        long dauDb = count("SELECT COUNT(*) FROM admin.user_activity WHERE day = ?", Date.valueOf(today));
        OverviewResponse.Counts counts = new OverviewResponse.Counts(
                count("SELECT COUNT(*) FROM identity.users"),
                count("SELECT COUNT(*) FROM identity.users WHERE created_at >= ?", ts(todayStart)),
                count("SELECT COUNT(*) FROM identity.users WHERE created_at >= ?", ts(weekStart)),
                count("SELECT COUNT(*) FROM identity.users WHERE status = 'BANNED'"),
                Math.max(dauDb, recorder.activeUsersToday()),
                count("SELECT COUNT(DISTINCT user_id) FROM admin.user_activity WHERE day >= ?", Date.valueOf(today.minusDays(6))),
                count("SELECT COUNT(DISTINCT user_id) FROM admin.user_activity WHERE day >= ?", Date.valueOf(today.minusDays(29))),
                count("SELECT COUNT(*) FROM content.posts WHERE status = 'ACTIVE'"),
                count("SELECT COUNT(*) FROM content.posts WHERE created_at >= ?", ts(todayStart)),
                count("SELECT COUNT(*) FROM content.comments WHERE status = 'ACTIVE'"),
                count("SELECT COUNT(*) FROM content.comments WHERE created_at >= ?", ts(todayStart)),
                count("SELECT COUNT(*) FROM chat.messages"),
                count("SELECT COUNT(*) FROM chat.messages WHERE created_at >= ?", ts(todayStart)),
                count("SELECT COUNT(*) FROM story.stories WHERE expires_at > ?", ts(Instant.now())),
                count("SELECT COUNT(*) FROM moderation.reports WHERE status = 'OPEN'"));

        Map<LocalDate, Long> users = perDay("identity.users", fromStart);
        Map<LocalDate, Long> posts = perDay("content.posts", fromStart);
        Map<LocalDate, Long> messages = perDay("chat.messages", fromStart);
        Map<LocalDate, Long> active = new HashMap<>();
        jdbc.query("SELECT day, COUNT(*) FROM admin.user_activity WHERE day >= ? GROUP BY day",
                rs -> {
                    active.put(rs.getDate(1).toLocalDate(), rs.getLong(2));
                }, Date.valueOf(from));
        active.merge(today, (long) recorder.activeUsersToday(), Math::max);

        List<OverviewResponse.DailyPoint> daily = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            daily.add(new OverviewResponse.DailyPoint(d, users.getOrDefault(d, 0L), posts.getOrDefault(d, 0L),
                    messages.getOrDefault(d, 0L), active.getOrDefault(d, 0L)));
        }
        return new OverviewResponse(counts, daily);
    }

    private Map<LocalDate, Long> perDay(String table, Instant from) {
        Map<LocalDate, Long> out = new HashMap<>();
        jdbc.query("SELECT (created_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, COUNT(*) FROM " + table
                        + " WHERE created_at >= ? GROUP BY 1",
                rs -> {
                    out.put(rs.getDate(1).toLocalDate(), rs.getLong(2));
                }, ts(from));
        return out;
    }

    private long count(String sql, Object... args) {
        Long v = jdbc.queryForObject(sql, Long.class, args);
        return v == null ? 0 : v;
    }

    private static Instant startOf(LocalDate d) {
        return d.atStartOfDay(MetricsRecorder.VN).toInstant();
    }

    private static Timestamp ts(Instant i) {
        return Timestamp.from(i);
    }
}
