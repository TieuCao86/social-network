package com.socialnetwork.module.moderation.internal.controller;

import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.module.admin.api.AuditLogApi;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.moderation.internal.dto.request.ReportStatusUpdateRequest;
import com.socialnetwork.module.moderation.internal.dto.response.ReportResponse;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportStatus;
import com.socialnetwork.module.moderation.internal.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** /api/admin/** đã giới hạn ROLE_ADMIN trong SecurityConfig */
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Tag(name = "Admin - Report", description = "Xem và xử lý báo cáo vi phạm")
public class AdminReportController {

    private final ReportService reportService;
    private final AuditLogApi auditLog;

    @Operation(summary = "Danh sách báo cáo theo trạng thái (mặc định: chờ xử lý)")
    @GetMapping
    public ApiResponse<Page<ReportResponse>> list(
            @RequestParam(defaultValue = "OPEN") ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ApiResponse.success(reportService.list(status, pageable));
    }

    @Operation(summary = "Đổi trạng thái báo cáo: RESOLVED (đã xử lý) / DISMISSED (không vi phạm) / OPEN")
    @PatchMapping("/{reportId}")
    public ApiResponse<ReportResponse> updateStatus(
            @AuthenticationPrincipal CustomUserDetails admin,
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportStatusUpdateRequest request
    ) {
        ReportResponse updated = reportService.updateStatus(reportId, admin.getUserId(), request.status());
        auditLog.record(admin.getUserId(), "REPORT_STATUS_CHANGED", "REPORT", reportId.toString(),
                "Đổi trạng thái báo cáo thành " + request.status());
        return ApiResponse.success(updated);
    }
}