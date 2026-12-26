package com.socialnetwork.module.admin.internal.monitoring;

/** Tình trạng máy chủ tại 1 thời điểm */
public record SystemSnapshot(
        int heapUsedMb, int heapMaxMb, int nonHeapMb, int threads, float cpuPercent,
        int dbActive, int dbIdle, int dbPending, int dbMax, int wsSessions, long uptimeSeconds
) {}
