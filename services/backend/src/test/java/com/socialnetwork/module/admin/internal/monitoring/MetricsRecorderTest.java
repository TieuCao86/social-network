package com.socialnetwork.module.admin.internal.monitoring;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MetricsRecorderTest {

    private static final SystemSnapshot SNAP = new SystemSnapshot(100, 256, 80, 30, 12.5f, 1, 4, 0, 10, 3, 60);

    @Test
    void closeMinute_countsRequestsErrorsAndUsers() {
        MetricsRecorder r = new MetricsRecorder(1000);
        UUID u = UUID.randomUUID();
        r.record("GET", "/api/posts/{id}", "/api/posts/1", 200, 20, u);
        r.record("GET", "/api/posts/{id}", "/api/posts/2", 404, 10, u);
        r.record("POST", "/api/posts", "/api/posts", 500, 30, null);

        MinuteSample m = r.closeMinute(SNAP);

        assertThat(m.requests()).isEqualTo(3);
        assertThat(m.errors4xx()).isEqualTo(1);
        assertThat(m.errors5xx()).isEqualTo(1);
        assertThat(m.maxMs()).isEqualTo(30);
        assertThat(m.activeUsers()).isEqualTo(1);
        assertThat(m.heapUsedMb()).isEqualTo(100);
        assertThat(r.activeUsersToday()).isEqualTo(1);
        // phút mới bắt đầu từ 0
        assertThat(r.closeMinute(SNAP).requests()).isZero();
    }

    @Test
    void samples_keepOnlySlowAndServerErrors() {
        MetricsRecorder r = new MetricsRecorder(1000);
        r.record("GET", "/a", "/a", 200, 50, null);
        r.record("GET", "/b", "/b", 200, 1500, null);
        r.record("GET", "/c", "/c", 503, 5, null);
        r.record("GET", "/d", "/d", 400, 5, null);

        assertThat(r.unflushedSamples()).extracting(RequestSample::kind).containsExactlyInAnyOrder("SLOW", "ERROR");
    }

    @Test
    void drain_includesFinishedDataAndRestoreRequeues() {
        MetricsRecorder r = new MetricsRecorder(1000);
        r.record("GET", "/a", "/a", 200, 5, UUID.randomUUID());
        r.closeMinute(SNAP);

        MetricsRecorder.FlushBatch batch = r.drain(true);
        assertThat(batch.minutes()).hasSize(1);
        assertThat(batch.endpoints()).hasSize(1);
        assertThat(batch.activity()).hasSize(1);
        assertThat(r.drain(true).isEmpty()).isTrue();

        r.restore(batch);
        assertThat(r.unflushedMinutes()).hasSize(1);
    }

    @Test
    void drain_keepsCurrentHourEndpointsUnlessShuttingDown() {
        MetricsRecorder r = new MetricsRecorder(1000);
        r.record("GET", "/a", "/a", 200, 5, null);

        assertThat(r.drain(false).endpoints()).isEmpty();
        assertThat(r.drain(true).endpoints()).hasSize(1);
    }

    @Test
    void reservoir_percentiles() {
        Reservoir res = new Reservoir(1000);
        for (int i = 1; i <= 100; i++) {
            res.add(i);
        }
        assertThat(res.percentile(50)).isEqualTo(50);
        assertThat(res.percentile(95)).isEqualTo(95);
        assertThat(new Reservoir(10).percentile(95)).isZero();
    }
}
