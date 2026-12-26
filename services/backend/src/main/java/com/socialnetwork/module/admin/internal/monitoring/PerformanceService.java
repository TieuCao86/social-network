package com.socialnetwork.module.admin.internal.monitoring;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.admin.internal.dto.PerformanceResponse;
import com.socialnetwork.module.admin.internal.dto.RequestSampleResponse;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/** Dữ liệu trang Hiệu năng: gộp số liệu đã lưu DB với phần còn trong RAM (chưa tới giờ ghi). */
@Service
@RequiredArgsConstructor
public class PerformanceService {

    /** Khoảng thời gian → số phút gộp mỗi điểm (khoảng 60–120 điểm trên biểu đồ) */
    static final Map<String, int[]> RANGES = Map.of(
            "1h", new int[]{60, 1},
            "6h", new int[]{360, 5},
            "24h", new int[]{1440, 15},
            "7d", new int[]{10080, 120},
            "30d", new int[]{43200, 360});

    private final MetricsStore store;
    private final MetricsRecorder recorder;
    private final SystemProbe probe;
    private final UserQueryApi userQueryApi;

    public PerformanceResponse performance(String range) {
        int[] cfg = RANGES.get(range);
        if (cfg == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        int bucket = cfg[1];
        Instant from = Instant.now().minus(Duration.ofMinutes(cfg[0]));

        List<MinuteSample> points = mergePoints(store.minuteBuckets(from, bucket), recorder.unflushedMinutes(), from, bucket);
        List<PerformanceResponse.EndpointStat> endpoints = mergeEndpoints(store.endpoints(from), recorder.unflushedEndpoints(from));

        long req = 0, e4 = 0, e5 = 0;
        int p95 = 0, heap = 0, pending = 0;
        for (MinuteSample m : points) {
            req += m.requests();
            e4 += m.errors4xx();
            e5 += m.errors5xx();
            p95 = Math.max(p95, m.p95Ms());
            heap = Math.max(heap, m.heapUsedMb());
            pending = Math.max(pending, m.dbPending());
        }
        double rate = req == 0 ? 0 : Math.round(e5 * 10000.0 / req) / 100.0;

        MinuteSample last = recorder.lastMinute();
        long uptimeMs = ManagementFactory.getRuntimeMXBean().getUptime();
        PerformanceResponse.Server server = new PerformanceResponse.Server(
                probe.snapshot(),
                Instant.now().minusMillis(uptimeMs),
                version(),
                System.getProperty("java.version"),
                last == null ? 0 : last.requests(),
                last == null ? 0 : last.p95Ms());

        return new PerformanceResponse(range, bucket, server,
                new PerformanceResponse.Totals(req, e4, e5, rate, p95, heap, pending), points, endpoints);
    }

    public List<RequestSampleResponse> samples(String kind, Instant before, int limit) {
        String k = kind == null || kind.isBlank() || "ALL".equalsIgnoreCase(kind) ? null : kind.toUpperCase();
        if (k != null && !k.equals("SLOW") && !k.equals("ERROR")) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        int n = Math.max(1, Math.min(limit, 100));
        Instant b = before == null ? Instant.now().plusSeconds(1) : before;

        List<RequestSample> all = new ArrayList<>(store.samples(k, b, n));
        recorder.unflushedSamples().stream()
                .filter(s -> s.at().isBefore(b) && (k == null || k.equals(s.kind())))
                .forEach(all::add);
        all.sort(Comparator.comparing(RequestSample::at).reversed());
        List<RequestSample> page = all.subList(0, Math.min(n, all.size()));

        Map<UUID, UserSummary> users = userQueryApi.findSummaries(
                page.stream().map(RequestSample::userId).filter(Objects::nonNull).distinct().toList());
        return page.stream().map(s -> new RequestSampleResponse(s.at(), s.kind(), s.method(), s.route(), s.path(),
                s.status(), s.durationMs(), s.userId(),
                s.userId() != null && users.containsKey(s.userId()) ? users.get(s.userId()).username() : null)).toList();
    }

    // ------------------------------------------------------------------ gộp

    static List<MinuteSample> mergePoints(List<MinuteSample> db, List<MinuteSample> mem, Instant from, int bucket) {
        TreeMap<Instant, MinuteSample> out = new TreeMap<>();
        db.forEach(m -> out.put(m.minute(), m));
        for (MinuteSample m : mem) {
            if (m.minute().isBefore(from)) continue;
            Instant key = binOf(m.minute(), bucket);
            MinuteSample b = new MinuteSample(key, m.requests(), m.errors4xx(), m.errors5xx(), m.p50Ms(), m.p95Ms(),
                    m.p99Ms(), m.maxMs(), m.heapUsedMb(), m.heapMaxMb(), m.nonHeapMb(), m.threads(), m.cpuPercent(),
                    m.dbActive(), m.dbIdle(), m.dbPending(), m.wsSessions(), m.activeUsers());
            out.merge(key, b, PerformanceService::combine);
        }
        return new ArrayList<>(out.values());
    }

    /** Gộp 2 điểm cùng khung: cộng số request, lấy lớn nhất cho độ trễ và tài nguyên */
    static MinuteSample combine(MinuteSample a, MinuteSample b) {
        int req = a.requests() + b.requests();
        int p50 = req == 0 ? 0 : (int) (((long) a.p50Ms() * a.requests() + (long) b.p50Ms() * b.requests()) / req);
        return new MinuteSample(a.minute(), req, a.errors4xx() + b.errors4xx(), a.errors5xx() + b.errors5xx(), p50,
                Math.max(a.p95Ms(), b.p95Ms()), Math.max(a.p99Ms(), b.p99Ms()), Math.max(a.maxMs(), b.maxMs()),
                Math.max(a.heapUsedMb(), b.heapUsedMb()), Math.max(a.heapMaxMb(), b.heapMaxMb()),
                Math.max(a.nonHeapMb(), b.nonHeapMb()), Math.max(a.threads(), b.threads()),
                (a.cpuPercent() + b.cpuPercent()) / 2f,
                Math.max(a.dbActive(), b.dbActive()), Math.max(a.dbIdle(), b.dbIdle()),
                Math.max(a.dbPending(), b.dbPending()), Math.max(a.wsSessions(), b.wsSessions()),
                Math.max(a.activeUsers(), b.activeUsers()));
    }

    /** Giống date_bin(bucket phút, t, '2000-01-01') của Postgres */
    static Instant binOf(Instant t, int bucketMinutes) {
        long origin = Instant.parse("2000-01-01T00:00:00Z").getEpochSecond();
        long size = bucketMinutes * 60L;
        long sec = t.getEpochSecond();
        return Instant.ofEpochSecond(origin + Math.floorDiv(sec - origin, size) * size);
    }

    static List<PerformanceResponse.EndpointStat> mergeEndpoints(List<EndpointRow> db, List<EndpointRow> mem) {
        Map<String, long[]> acc = new HashMap<>(); // requests, errors, totalMs, maxMs, p95
        Map<String, String[]> names = new HashMap<>();
        List<EndpointRow> all = new ArrayList<>(db);
        all.addAll(mem);
        for (EndpointRow r : all) {
            String key = r.method() + " " + r.route();
            names.putIfAbsent(key, new String[]{r.method(), r.route()});
            long[] a = acc.computeIfAbsent(key, k -> new long[5]);
            a[0] += r.requests();
            a[1] += r.errors();
            a[2] += r.totalMs();
            a[3] = Math.max(a[3], r.maxMs());
            a[4] = Math.max(a[4], r.p95Ms());
        }
        return acc.entrySet().stream()
                .map(e -> {
                    long[] a = e.getValue();
                    String[] n = names.get(e.getKey());
                    return new PerformanceResponse.EndpointStat(n[0], n[1], a[0], a[1],
                            a[0] == 0 ? 0 : (int) (a[2] / a[0]), (int) a[4], (int) a[3], a[2]);
                })
                .sorted(Comparator.comparingLong(PerformanceResponse.EndpointStat::totalMs).reversed())
                .limit(30)
                .toList();
    }

    /** Render tự đặt RENDER_GIT_COMMIT: biết đang chạy commit nào */
    private static String version() {
        String commit = System.getenv("RENDER_GIT_COMMIT");
        return commit == null || commit.isBlank() ? "local" : commit.substring(0, Math.min(7, commit.length()));
    }
}
