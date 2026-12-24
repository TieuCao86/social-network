package com.socialnetwork.common.ratelimit;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

/**
 * Đếm số lần theo key trong một khung thời gian cố định (fixed window), lưu trong RAM.
 * Đủ dùng khi backend chạy 1 instance (Render free). Chạy nhiều instance thì chuyển sang Redis.
 */
@Component
public class RateLimiter {

    /** Quá số key này thì dọn các khung đã hết hạn (tránh map phình mãi) */
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(long expiresAt, AtomicInteger count) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    public RateLimiter() {
        this(System::currentTimeMillis);
    }

    /** Cho test: truyền đồng hồ giả */
    RateLimiter(LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * Tính thêm 1 lần cho key.
     *
     * @return 0 nếu còn trong hạn mức, ngược lại số giây phải chờ đến khi khung mới bắt đầu
     */
    public long hit(String key, int limit, Duration window) {
        long now = clock.getAsLong();
        Window w = windows.compute(key, (k, old) ->
                old == null || old.expiresAt() <= now
                        ? new Window(now + window.toMillis(), new AtomicInteger())
                        : old);
        int count = w.count().incrementAndGet();

        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.entrySet().removeIf(e -> e.getValue().expiresAt() <= now);
        }
        return count <= limit ? 0 : secondsUntil(w.expiresAt(), now);
    }

    /**
     * Key đã chạm hạn mức chưa (không tính thêm lần nào).
     *
     * @return 0 nếu chưa, ngược lại số giây còn bị khoá
     */
    public long blockedFor(String key, int limit) {
        long now = clock.getAsLong();
        Window w = windows.get(key);
        if (w == null || w.expiresAt() <= now || w.count().get() < limit) {
            return 0;
        }
        return secondsUntil(w.expiresAt(), now);
    }

    public void reset(String key) {
        windows.remove(key);
    }

    private static long secondsUntil(long time, long now) {
        return Math.max(1, (time - now + 999) / 1000);
    }
}