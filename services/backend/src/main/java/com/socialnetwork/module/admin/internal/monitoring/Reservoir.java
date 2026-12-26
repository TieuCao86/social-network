package com.socialnetwork.module.admin.internal.monitoring;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Giữ tối đa {@code capacity} mẫu thời gian phản hồi bằng reservoir sampling,
 * đủ để tính p50/p95/p99 gần đúng mà RAM không tăng theo số request.
 */
final class Reservoir {

    private final int[] values;
    private long seen;

    Reservoir(int capacity) {
        this.values = new int[capacity];
    }

    synchronized void add(int v) {
        if (seen < values.length) {
            values[(int) seen] = v;
        } else {
            long r = ThreadLocalRandom.current().nextLong(seen + 1);
            if (r < values.length) {
                values[(int) r] = v;
            }
        }
        seen++;
    }

    /** p trong khoảng 0..100. Chưa có mẫu thì trả 0. */
    synchronized int percentile(double p) {
        int n = (int) Math.min(seen, values.length);
        if (n == 0) {
            return 0;
        }
        int[] copy = Arrays.copyOf(values, n);
        Arrays.sort(copy);
        int idx = (int) Math.ceil(p / 100.0 * n) - 1;
        return copy[Math.max(0, Math.min(n - 1, idx))];
    }
}
