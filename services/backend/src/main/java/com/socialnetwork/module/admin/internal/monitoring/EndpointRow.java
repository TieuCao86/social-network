package com.socialnetwork.module.admin.internal.monitoring;

import java.time.Instant;

/** Thống kê 1 endpoint trong 1 giờ (1 dòng admin.endpoint_hourly) */
public record EndpointRow(Instant hour, String method, String route,
                          int requests, int errors, long totalMs, int maxMs, int p95Ms) {}
