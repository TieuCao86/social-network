package com.socialnetwork.module.admin.internal.monitoring;

import java.time.Instant;

/** Số liệu của 1 phút (1 dòng admin.metric_minutes) */
public record MinuteSample(
        Instant minute,
        int requests, int errors4xx, int errors5xx,
        int p50Ms, int p95Ms, int p99Ms, int maxMs,
        int heapUsedMb, int heapMaxMb, int nonHeapMb, int threads, float cpuPercent,
        int dbActive, int dbIdle, int dbPending, int wsSessions, int activeUsers
) {}
