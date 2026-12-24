package com.socialnetwork.common.ratelimit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final RateLimiter limiter = new RateLimiter(now::get);
    private final Duration minute = Duration.ofMinutes(1);

    @Test
    @DisplayName("Trong hạn mức trả 0, vượt thì trả số giây phải chờ")
    void hit_ExceedsLimit() {
        for (int i = 0; i < 3; i++) {
            assertEquals(0, limiter.hit("k", 3, minute));
        }
        now.addAndGet(20_000);                       // 20 giây sau
        assertEquals(40, limiter.hit("k", 3, minute)); // còn 40 giây của khung
    }

    @Test
    @DisplayName("Hết khung thời gian thì đếm lại từ đầu")
    void hit_NewWindowResets() {
        for (int i = 0; i < 4; i++) {
            limiter.hit("k", 3, minute);
        }
        now.addAndGet(60_000);
        assertEquals(0, limiter.hit("k", 3, minute));
    }

    @Test
    @DisplayName("blockedFor không tính thêm; reset xoá bộ đếm")
    void blockedFor_AndReset() {
        limiter.hit("k", 2, minute);
        assertEquals(0, limiter.blockedFor("k", 2));
        limiter.hit("k", 2, minute);
        assertTrue(limiter.blockedFor("k", 2) > 0);

        limiter.reset("k");
        assertEquals(0, limiter.blockedFor("k", 2));
    }

    @Test
    @DisplayName("Mỗi key đếm riêng")
    void keysAreIndependent() {
        limiter.hit("a", 1, minute);
        assertTrue(limiter.hit("a", 1, minute) > 0);
        assertEquals(0, limiter.hit("b", 1, minute));
    }
}