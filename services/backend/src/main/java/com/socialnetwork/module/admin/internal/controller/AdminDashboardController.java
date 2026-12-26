package com.socialnetwork.module.admin.internal.controller;

import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.module.admin.internal.audit.AuditLog;
import com.socialnetwork.module.admin.internal.audit.AuditLogRepository;
import com.socialnetwork.module.admin.internal.dto.AuditLogResponse;
import com.socialnetwork.module.admin.internal.dto.OverviewResponse;
import com.socialnetwork.module.admin.internal.dto.PerformanceResponse;
import com.socialnetwork.module.admin.internal.dto.RequestSampleResponse;
import com.socialnetwork.module.admin.internal.monitoring.PerformanceService;
import com.socialnetwork.module.admin.internal.stats.OverviewService;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** /api/admin/** đã giới hạn ROLE_ADMIN trong SecurityConfig */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin - Dashboard", description = "Tổng quan, hiệu năng, nhật ký thao tác")
public class AdminDashboardController {

    private final OverviewService overviewService;
    private final PerformanceService performanceService;
    private final AuditLogRepository auditLogRepository;
    private final UserQueryApi userQueryApi;

    @Operation(summary = "Số liệu tổng quan + biểu đồ 30 ngày")
    @GetMapping("/overview")
    public ApiResponse<OverviewResponse> overview() {
        return ApiResponse.success(overviewService.overview());
    }

    @Operation(summary = "Hiệu năng máy chủ và API. range = 1h | 6h | 24h | 7d | 30d")
    @GetMapping("/performance")
    public ApiResponse<PerformanceResponse> performance(@RequestParam(defaultValue = "1h") String range) {
        return ApiResponse.success(performanceService.performance(range));
    }

    @Operation(summary = "Request chậm hoặc lỗi 5xx gần đây. kind = ALL | SLOW | ERROR; before để xem cũ hơn")
    @GetMapping("/performance/requests")
    public ApiResponse<List<RequestSampleResponse>> requests(
            @RequestParam(defaultValue = "ALL") String kind,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant before,
            @RequestParam(defaultValue = "50") int limit) {
        return ApiResponse.success(performanceService.samples(kind, before, limit));
    }

    @Operation(summary = "Nhật ký thao tác quản trị (mới nhất trước)")
    @GetMapping("/audit-logs")
    public ApiResponse<Page<AuditLogResponse>> auditLogs(
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<AuditLog> logs = action == null || action.isBlank()
                ? auditLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                : auditLogRepository.findByActionOrderByCreatedAtDesc(action, pageable);
        Map<UUID, UserSummary> actors = userQueryApi.findSummaries(
                logs.getContent().stream().map(AuditLog::getActorId).filter(Objects::nonNull).distinct().toList());
        return ApiResponse.success(logs.map(l -> new AuditLogResponse(
                l.getId(), l.getActorId(),
                l.getActorId() == null ? "Hệ thống"
                        : actors.containsKey(l.getActorId()) ? actors.get(l.getActorId()).username() : null,
                l.getAction(), l.getTargetType(), l.getTargetId(), l.getDetail(), l.getCreatedAt())));
    }
}
