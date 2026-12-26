package com.socialnetwork.module.admin.internal.monitoring;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Gom số liệu request trong RAM. Mỗi phút chốt thành 1 {@link MinuteSample};
 * mỗi giờ {@link MonitoringScheduler} ghi cả lô xuống DB.
 *
 * <p>Ghi theo lô mỗi giờ (không ghi mỗi phút) để Neon được ngủ giữa các lần ghi:
 * Neon free chỉ có 100 giờ tính toán/tháng, ghi mỗi phút sẽ giữ DB thức 24/7 và hết hạn mức giữa tháng.
 */
@Component
public class MetricsRecorder {

    public static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    /** Giữ 24 giờ gần nhất trong RAM cho biểu đồ trực tiếp */
    static final int RECENT_MINUTES = 24 * 60;
    /** Tối đa số request chậm/lỗi lưu giữa 2 lần ghi DB (chống tràn khi có sự cố hàng loạt) */
    static final int MAX_SAMPLES_PER_FLUSH = 300;
    /** Tối đa số endpoint khác nhau theo dõi mỗi giờ */
    static final int MAX_ROUTES_PER_HOUR = 150;

    private final int slowMs;

    private final AtomicReference<Bucket> current = new AtomicReference<>(new Bucket(minuteOf(Instant.now())));
    private final Deque<MinuteSample> recent = new ArrayDeque<>();
    private final List<MinuteSample> unflushed = new ArrayList<>();

    private final Map<Instant, Map<String, EndpointAcc>> endpoints = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<RequestSample> samples = new ConcurrentLinkedQueue<>();
    private final AtomicInteger sampleCount = new AtomicInteger();

    private volatile LocalDate today = LocalDate.now(VN);
    private final Set<UUID> todayUsers = ConcurrentHashMap.newKeySet();
    private final Set<UserDay> pendingActivity = ConcurrentHashMap.newKeySet();

    public MetricsRecorder(@Value("${app.monitoring.slow-ms:1500}") int slowMs) {
        this.slowMs = slowMs;
    }

    // ------------------------------------------------------------------ ghi nhận request

    public void record(String method, String route, String path, int status, long durationMs, UUID userId) {
        int ms = (int) Math.min(durationMs, Integer.MAX_VALUE);
        Instant now = Instant.now();

        Bucket b = current.get();
        b.requests.incrementAndGet();
        if (status >= 500) {
            b.errors5xx.incrementAndGet();
        } else if (status >= 400) {
            b.errors4xx.incrementAndGet();
        }
        b.maxMs.accumulateAndGet(ms, Math::max);
        b.durations.add(ms);
        if (userId != null) {
            b.users.add(userId);
            trackActivity(userId);
        }

        Map<String, EndpointAcc> hour = endpoints.computeIfAbsent(now.truncatedTo(ChronoUnit.HOURS), h -> new ConcurrentHashMap<>());
        String key = method + " " + route;
        EndpointAcc acc = hour.get(key);
        if (acc == null && hour.size() < MAX_ROUTES_PER_HOUR) {
            acc = hour.computeIfAbsent(key, k -> new EndpointAcc(method, route));
        }
        if (acc != null) {
            acc.add(ms, status >= 500);
        }

        String kind = status >= 500 ? "ERROR" : ms >= slowMs ? "SLOW" : null;
        if (kind != null && sampleCount.incrementAndGet() <= MAX_SAMPLES_PER_FLUSH) {
            samples.add(new RequestSample(now, kind, method, route, cut(path, 300), status, ms, userId));
        }
    }

    private void trackActivity(UUID userId) {
        LocalDate d = LocalDate.now(VN);
        if (!d.equals(today)) {
            synchronized (this) {
                if (!d.equals(today)) {
                    today = d;
                    todayUsers.clear();
                }
            }
        }
        if (todayUsers.add(userId)) {
            pendingActivity.add(new UserDay(d, userId));
        }
    }

    // ------------------------------------------------------------------ chốt phút

    /** Gọi mỗi phút: chốt phút vừa qua kèm tình trạng máy chủ */
    public MinuteSample closeMinute(SystemSnapshot s) {
        Bucket b = current.getAndSet(new Bucket(minuteOf(Instant.now())));
        MinuteSample m = new MinuteSample(
                b.minute, b.requests.get(), b.errors4xx.get(), b.errors5xx.get(),
                b.durations.percentile(50), b.durations.percentile(95), b.durations.percentile(99), b.maxMs.get(),
                s.heapUsedMb(), s.heapMaxMb(), s.nonHeapMb(), s.threads(), s.cpuPercent(),
                s.dbActive(), s.dbIdle(), s.dbPending(), s.wsSessions(), b.users.size());
        synchronized (recent) {
            recent.addLast(m);
            while (recent.size() > RECENT_MINUTES) {
                recent.removeFirst();
            }
            unflushed.add(m);
        }
        return m;
    }

    // ------------------------------------------------------------------ lấy lô để ghi DB

    /**
     * Lấy toàn bộ dữ liệu chưa ghi. includeCurrentHour=false: thống kê endpoint của giờ đang chạy
     * giữ lại trong RAM (ghi khi hết giờ); true khi tắt máy chủ.
     */
    public FlushBatch drain(boolean includeCurrentHour) {
        List<MinuteSample> minutes;
        synchronized (recent) {
            minutes = new ArrayList<>(unflushed);
            unflushed.clear();
        }

        Instant thisHour = Instant.now().truncatedTo(ChronoUnit.HOURS);
        List<EndpointRow> rows = new ArrayList<>();
        Iterator<Map.Entry<Instant, Map<String, EndpointAcc>>> it = endpoints.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Instant, Map<String, EndpointAcc>> e = it.next();
            if (!includeCurrentHour && !e.getKey().isBefore(thisHour)) {
                continue;
            }
            e.getValue().values().forEach(a -> rows.add(a.toRow(e.getKey())));
            it.remove();
        }

        List<RequestSample> s = new ArrayList<>();
        RequestSample r;
        while ((r = samples.poll()) != null) {
            s.add(r);
        }
        sampleCount.set(0);

        List<UserDay> activity = new ArrayList<>(pendingActivity);
        pendingActivity.removeAll(activity);

        return new FlushBatch(minutes, rows, s, activity);
    }

    /** Ghi DB thất bại: trả phút và hoạt động về hàng chờ để lần sau ghi lại (endpoint/mẫu bỏ qua) */
    public void restore(FlushBatch batch) {
        synchronized (recent) {
            unflushed.addAll(0, batch.minutes());
        }
        pendingActivity.addAll(batch.activity());
    }

    // ------------------------------------------------------------------ đọc cho trang quản trị

    /** Các phút chưa ghi xuống DB (để gộp với dữ liệu DB khi vẽ biểu đồ) */
    public List<MinuteSample> unflushedMinutes() {
        synchronized (recent) {
            return new ArrayList<>(unflushed);
        }
    }

    /** Phút gần nhất đã chốt, null nếu máy chủ vừa khởi động */
    public MinuteSample lastMinute() {
        synchronized (recent) {
            return recent.peekLast();
        }
    }

    /** Thống kê endpoint đang nằm trong RAM (chưa ghi DB), từ giờ {@code from} trở đi */
    public List<EndpointRow> unflushedEndpoints(Instant from) {
        List<EndpointRow> rows = new ArrayList<>();
        endpoints.forEach((hour, map) -> {
            if (!hour.plus(1, ChronoUnit.HOURS).isBefore(from)) {
                map.values().forEach(a -> rows.add(a.toRow(hour)));
            }
        });
        return rows;
    }

    public List<RequestSample> unflushedSamples() {
        return new ArrayList<>(samples);
    }

    public int activeUsersToday() {
        return LocalDate.now(VN).equals(today) ? todayUsers.size() : 0;
    }

    // ------------------------------------------------------------------ helpers

    static Instant minuteOf(Instant t) {
        return t.truncatedTo(ChronoUnit.MINUTES);
    }

    static String cut(String s, int max) {
        return s == null ? "" : s.length() <= max ? s : s.substring(0, max);
    }

    public record UserDay(LocalDate day, UUID userId) {}

    public record FlushBatch(List<MinuteSample> minutes, List<EndpointRow> endpoints,
                             List<RequestSample> samples, List<UserDay> activity) {
        public boolean isEmpty() {
            return minutes.isEmpty() && endpoints.isEmpty() && samples.isEmpty() && activity.isEmpty();
        }
    }

    private static final class Bucket {
        final Instant minute;
        final AtomicInteger requests = new AtomicInteger();
        final AtomicInteger errors4xx = new AtomicInteger();
        final AtomicInteger errors5xx = new AtomicInteger();
        final AtomicInteger maxMs = new AtomicInteger();
        final Reservoir durations = new Reservoir(2048);
        final Set<UUID> users = ConcurrentHashMap.newKeySet();

        Bucket(Instant minute) {
            this.minute = minute;
        }
    }

    private static final class EndpointAcc {
        final String method;
        final String route;
        final AtomicInteger count = new AtomicInteger();
        final AtomicInteger errors = new AtomicInteger();
        final AtomicLong totalMs = new AtomicLong();
        final AtomicInteger maxMs = new AtomicInteger();
        final Reservoir durations = new Reservoir(256);

        EndpointAcc(String method, String route) {
            this.method = method;
            this.route = route;
        }

        void add(int ms, boolean error) {
            count.incrementAndGet();
            if (error) {
                errors.incrementAndGet();
            }
            totalMs.addAndGet(ms);
            maxMs.accumulateAndGet(ms, Math::max);
            durations.add(ms);
        }

        EndpointRow toRow(Instant hour) {
            return new EndpointRow(hour, method, route, count.get(), errors.get(), totalMs.get(), maxMs.get(),
                    durations.percentile(95));
        }
    }
}
