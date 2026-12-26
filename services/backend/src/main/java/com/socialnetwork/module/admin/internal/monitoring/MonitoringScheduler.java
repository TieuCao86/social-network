package com.socialnetwork.module.admin.internal.monitoring;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Mỗi phút: chốt số liệu phút vừa qua (chỉ trong RAM).
 * Mỗi giờ: ghi cả lô xuống DB, và mỗi ngày 1 lần xoá dữ liệu quá hạn.
 * Khi tắt máy chủ (deploy mới): ghi nốt phần còn lại.
 * Tắt bằng app.monitoring.enabled=false (test tắt sẵn).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class MonitoringScheduler {

    static final Duration KEEP_MINUTES = Duration.ofDays(30);
    static final Duration KEEP_ENDPOINTS = Duration.ofDays(90);
    static final Duration KEEP_SAMPLES = Duration.ofDays(30);
    static final int KEEP_ACTIVITY_DAYS = 400;

    private final MetricsRecorder recorder;
    private final SystemProbe probe;
    private final MetricsStore store;

    private LocalDate lastCleanup;

    @Scheduled(cron = "0 * * * * *")
    public void everyMinute() {
        try {
            recorder.closeMinute(probe.snapshot());
        } catch (Exception ex) {
            log.warn("Không chốt được số liệu phút: {}", ex.getMessage());
        }
    }

    @Scheduled(cron = "5 0 * * * *")
    public void everyHour() {
        flush(false);
        cleanupOncePerDay();
    }

    @PreDestroy
    public void onShutdown() {
        everyMinute();
        flush(true);
    }

    synchronized void flush(boolean includeCurrentHour) {
        MetricsRecorder.FlushBatch batch = recorder.drain(includeCurrentHour);
        if (batch.isEmpty()) {
            return;
        }
        try {
            store.insertMinutes(batch.minutes());
            store.upsertEndpoints(batch.endpoints());
            store.insertSamples(batch.samples());
            store.insertActivity(batch.activity());
            log.info("Đã lưu số liệu hiệu năng: {} phút, {} endpoint, {} request chậm/lỗi, {} lượt hoạt động",
                    batch.minutes().size(), batch.endpoints().size(), batch.samples().size(), batch.activity().size());
        } catch (Exception ex) {
            log.error("Lưu số liệu hiệu năng thất bại, sẽ thử lại giờ sau: {}", ex.getMessage());
            recorder.restore(batch);
        }
    }

    private void cleanupOncePerDay() {
        LocalDate today = LocalDate.now(MetricsRecorder.VN);
        if (today.equals(lastCleanup)) {
            return;
        }
        try {
            Instant now = Instant.now();
            store.deleteOld(now.minus(KEEP_MINUTES), now.minus(KEEP_ENDPOINTS), now.minus(KEEP_SAMPLES),
                    today.minusDays(KEEP_ACTIVITY_DAYS));
            lastCleanup = today;
        } catch (Exception ex) {
            log.warn("Xoá số liệu cũ thất bại: {}", ex.getMessage());
        }
    }
}
