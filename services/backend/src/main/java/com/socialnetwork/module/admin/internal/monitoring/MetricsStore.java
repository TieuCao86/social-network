package com.socialnetwork.module.admin.internal.monitoring;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Đọc/ghi các bảng admin.* bằng SQL thuần (Postgres). */
@Repository
@RequiredArgsConstructor
public class MetricsStore {

    private final JdbcTemplate jdbc;

    // ------------------------------------------------------------------ ghi

    public void insertMinutes(List<MinuteSample> rows) {
        if (rows.isEmpty()) return;
        jdbc.batchUpdate("""
                INSERT INTO admin.metric_minutes (minute, requests, errors_4xx, errors_5xx, p50_ms, p95_ms, p99_ms, max_ms,
                  heap_used_mb, heap_max_mb, non_heap_mb, threads, cpu_percent, db_active, db_idle, db_pending,
                  ws_sessions, active_users)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                ON CONFLICT (minute) DO NOTHING
                """, rows, 200, (ps, m) -> {
            ps.setTimestamp(1, Timestamp.from(m.minute()));
            ps.setInt(2, m.requests());
            ps.setInt(3, m.errors4xx());
            ps.setInt(4, m.errors5xx());
            ps.setInt(5, m.p50Ms());
            ps.setInt(6, m.p95Ms());
            ps.setInt(7, m.p99Ms());
            ps.setInt(8, m.maxMs());
            ps.setInt(9, m.heapUsedMb());
            ps.setInt(10, m.heapMaxMb());
            ps.setInt(11, m.nonHeapMb());
            ps.setInt(12, m.threads());
            ps.setFloat(13, m.cpuPercent());
            ps.setInt(14, m.dbActive());
            ps.setInt(15, m.dbIdle());
            ps.setInt(16, m.dbPending());
            ps.setInt(17, m.wsSessions());
            ps.setInt(18, m.activeUsers());
        });
    }

    /** Cộng dồn: phần giờ đã ghi lúc tắt máy chủ vẫn cộng tiếp được với phần còn lại */
    public void upsertEndpoints(List<EndpointRow> rows) {
        if (rows.isEmpty()) return;
        jdbc.batchUpdate("""
                INSERT INTO admin.endpoint_hourly (hour, method, route, requests, errors, total_ms, max_ms, p95_ms)
                VALUES (?,?,?,?,?,?,?,?)
                ON CONFLICT (hour, method, route) DO UPDATE SET
                  requests = admin.endpoint_hourly.requests + EXCLUDED.requests,
                  errors   = admin.endpoint_hourly.errors + EXCLUDED.errors,
                  total_ms = admin.endpoint_hourly.total_ms + EXCLUDED.total_ms,
                  max_ms   = GREATEST(admin.endpoint_hourly.max_ms, EXCLUDED.max_ms),
                  p95_ms   = GREATEST(admin.endpoint_hourly.p95_ms, EXCLUDED.p95_ms)
                """, rows, 200, (ps, r) -> {
            ps.setTimestamp(1, Timestamp.from(r.hour()));
            ps.setString(2, r.method());
            ps.setString(3, r.route());
            ps.setInt(4, r.requests());
            ps.setInt(5, r.errors());
            ps.setLong(6, r.totalMs());
            ps.setInt(7, r.maxMs());
            ps.setInt(8, r.p95Ms());
        });
    }

    public void insertSamples(List<RequestSample> rows) {
        if (rows.isEmpty()) return;
        jdbc.batchUpdate("""
                INSERT INTO admin.request_samples (at, kind, method, route, path, status, duration_ms, user_id)
                VALUES (?,?,?,?,?,?,?,?)
                """, rows, 200, (ps, s) -> {
            ps.setTimestamp(1, Timestamp.from(s.at()));
            ps.setString(2, s.kind());
            ps.setString(3, s.method());
            ps.setString(4, s.route());
            ps.setString(5, s.path());
            ps.setInt(6, s.status());
            ps.setInt(7, s.durationMs());
            ps.setObject(8, s.userId());
        });
    }

    public void insertActivity(List<MetricsRecorder.UserDay> rows) {
        if (rows.isEmpty()) return;
        jdbc.batchUpdate("INSERT INTO admin.user_activity (day, user_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                rows, 500, (ps, a) -> {
                    ps.setDate(1, Date.valueOf(a.day()));
                    ps.setObject(2, a.userId());
                });
    }

    /** Xoá dữ liệu cũ để không vượt dung lượng 0,5–1 GB của Neon free */
    public void deleteOld(Instant minutesBefore, Instant endpointsBefore, Instant samplesBefore, LocalDate activityBefore) {
        jdbc.update("DELETE FROM admin.metric_minutes WHERE minute < ?", Timestamp.from(minutesBefore));
        jdbc.update("DELETE FROM admin.endpoint_hourly WHERE hour < ?", Timestamp.from(endpointsBefore));
        jdbc.update("DELETE FROM admin.request_samples WHERE at < ?", Timestamp.from(samplesBefore));
        jdbc.update("DELETE FROM admin.user_activity WHERE day < ?", Date.valueOf(activityBefore));
    }

    // ------------------------------------------------------------------ đọc

    /** Gộp các phút theo khung bucketMinutes (date_bin cần Postgres 14+, Neon đáp ứng) */
    public List<MinuteSample> minuteBuckets(Instant from, int bucketMinutes) {
        return jdbc.query("""
                SELECT date_bin(make_interval(mins => ?), minute, TIMESTAMPTZ '2000-01-01') AS t,
                  SUM(requests), SUM(errors_4xx), SUM(errors_5xx),
                  COALESCE(SUM(p50_ms::bigint * requests) / NULLIF(SUM(requests), 0), 0),
                  MAX(p95_ms), MAX(p99_ms), MAX(max_ms),
                  MAX(heap_used_mb), MAX(heap_max_mb), MAX(non_heap_mb), MAX(threads), AVG(cpu_percent),
                  MAX(db_active), MAX(db_idle), MAX(db_pending), MAX(ws_sessions), MAX(active_users)
                FROM admin.metric_minutes
                WHERE minute >= ?
                GROUP BY 1 ORDER BY 1
                """, (rs, i) -> new MinuteSample(
                rs.getTimestamp(1).toInstant(),
                rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5), rs.getInt(6), rs.getInt(7), rs.getInt(8),
                rs.getInt(9), rs.getInt(10), rs.getInt(11), rs.getInt(12), rs.getFloat(13),
                rs.getInt(14), rs.getInt(15), rs.getInt(16), rs.getInt(17), rs.getInt(18)),
                bucketMinutes, Timestamp.from(from));
    }

    public List<EndpointRow> endpoints(Instant from) {
        return jdbc.query("""
                SELECT method, route, SUM(requests), SUM(errors), SUM(total_ms), MAX(max_ms), MAX(p95_ms)
                FROM admin.endpoint_hourly WHERE hour >= ?
                GROUP BY method, route
                """, (rs, i) -> new EndpointRow(from, rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4),
                rs.getLong(5), rs.getInt(6), rs.getInt(7)), Timestamp.from(from.minusSeconds(3599)));
    }

    public List<RequestSample> samples(String kind, Instant before, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT at, kind, method, route, path, status, duration_ms, user_id FROM admin.request_samples WHERE at < ?");
        args.add(Timestamp.from(before));
        if (kind != null) {
            sql.append(" AND kind = ?");
            args.add(kind);
        }
        sql.append(" ORDER BY at DESC LIMIT ?");
        args.add(limit);
        return jdbc.query(sql.toString(), (rs, i) -> new RequestSample(
                rs.getTimestamp(1).toInstant(), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getInt(6), rs.getInt(7), rs.getObject(8, UUID.class)), args.toArray());
    }
}
