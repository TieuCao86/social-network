package com.socialnetwork.module.moderation.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.moderation.internal.dto.request.ReportCreateRequest;
import com.socialnetwork.module.moderation.internal.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@Tag(name = "Report", description = "Báo cáo bài viết / trang cá nhân vi phạm")
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "Gửi báo cáo", description = "Báo cáo lại cùng nội dung vẫn trả thành công, không tạo bản trùng.")
    @PostMapping
    public ApiResponse<Void> create(@AuthenticationPrincipal CustomUserDetails u,
                                    @Valid @RequestBody ReportCreateRequest request) {
        if (u == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        reportService.create(u.getUserId(), request);
        return ApiResponse.success("Đã gửi báo cáo", null);
    }
}