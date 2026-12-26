package com.socialnetwork.module.admin.internal.monitoring;

import com.socialnetwork.module.admin.internal.dto.PerformanceResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PerformanceServiceTest {

    private static MinuteSample m(String t, int req, int p95) {
        return new MinuteSample(Instant.parse(t), req, 0, 1, 10, p95, p95, p95, 100, 256, 50, 20, 5f, 1, 2, 0, 0, 1);
    }

    @Test
    void binOf_matchesPostgresDateBin() {
        assertThat(PerformanceService.binOf(Instant.parse("2026-12-26T10:07:30Z"), 15))
                .isEqualTo(Instant.parse("2026-12-26T10:00:00Z"));
        assertThat(PerformanceService.binOf(Instant.parse("2026-12-26T10:17:00Z"), 15))
                .isEqualTo(Instant.parse("2026-12-26T10:15:00Z"));
    }

    @Test
    void mergePoints_combinesDbAndMemoryInSameBucket() {
        List<MinuteSample> db = List.of(m("2026-12-26T10:00:00Z", 10, 100));
        List<MinuteSample> mem = List.of(m("2026-12-26T10:07:00Z", 5, 300), m("2026-12-26T10:20:00Z", 2, 50));

        List<MinuteSample> out = PerformanceService.mergePoints(db, mem, Instant.parse("2026-12-26T09:00:00Z"), 15);

        assertThat(out).hasSize(2);
        assertThat(out.get(0).requests()).isEqualTo(15);
        assertThat(out.get(0).errors5xx()).isEqualTo(2);
        assertThat(out.get(0).p95Ms()).isEqualTo(300);
        assertThat(out.get(1).minute()).isEqualTo(Instant.parse("2026-12-26T10:15:00Z"));
    }

    @Test
    void mergeEndpoints_sumsAndSortsByTotalTime() {
        Instant h = Instant.parse("2026-12-26T10:00:00Z");
        List<EndpointRow> db = List.of(new EndpointRow(h, "GET", "/a", 10, 0, 100, 30, 20));
        List<EndpointRow> mem = List.of(new EndpointRow(h, "GET", "/a", 10, 1, 300, 90, 60),
                new EndpointRow(h, "GET", "/b", 1, 0, 1000, 1000, 1000));

        List<PerformanceResponse.EndpointStat> out = PerformanceService.mergeEndpoints(db, mem);

        assertThat(out.get(0).route()).isEqualTo("/b");
        PerformanceResponse.EndpointStat a = out.get(1);
        assertThat(a.requests()).isEqualTo(20);
        assertThat(a.errors()).isEqualTo(1);
        assertThat(a.avgMs()).isEqualTo(20);
        assertThat(a.maxMs()).isEqualTo(90);
        assertThat(a.p95Ms()).isEqualTo(60);
    }
}
