package com.socialnetwork.module.admin.internal.dto;

import com.socialnetwork.module.admin.internal.monitoring.MinuteSample;
import com.socialnetwork.module.admin.internal.monitoring.SystemSnapshot;

import java.time.Instant;
import java.util.List;

/**
 * @param bucketMinutes mỗi điểm trên biểu đồ gộp bao nhiêu phút
 * @param points        p95/p99 của 1 điểm gộp là giá trị cao nhất trong khung đó
 */
public record PerformanceResponse(
        String range,
        int bucketMinutes,
        Server server,
        Totals totals,
        List<MinuteSample> points,
        List<EndpointStat> endpoints
) {
    public record Server(SystemSnapshot now, Instant startedAt, String version, String javaVersion,
                         int requestsLastMinute, int p95LastMinute) {}

    public record Totals(long requests, long errors4xx, long errors5xx, double errorRatePercent,
                         int p95MaxMs, int peakHeapMb, int peakDbPending) {}

    public record EndpointStat(String method, String route, long requests, long errors,
                               int avgMs, int p95Ms, int maxMs, long totalMs) {}
}
