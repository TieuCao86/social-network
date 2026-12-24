package com.socialnetwork.module.moderation.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.ratelimit.RateLimiter;
import com.socialnetwork.module.moderation.internal.dto.request.ReportCreateRequest;
import com.socialnetwork.module.moderation.internal.dto.response.ReportResponse;
import com.socialnetwork.module.moderation.internal.entity.Report;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportReason;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportStatus;
import com.socialnetwork.module.moderation.internal.repository.ReportRepository;
import com.socialnetwork.module.moderation.internal.service.ReportService;
import com.socialnetwork.module.post.api.PostQueryApi;
import com.socialnetwork.module.user.api.UserQueryApi;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {

    /** Một người tối đa 20 báo cáo mỗi giờ (chống spam báo cáo) */
    static final int MAX_REPORTS_PER_HOUR = 20;

    private final ReportRepository reportRepository;
    private final PostQueryApi postQueryApi;
    private final UserQueryApi userQueryApi;
    private final RateLimiter rateLimiter;

    @Override
    @Transactional
    public void create(UUID reporterId, ReportCreateRequest req) {
        if (rateLimiter.hit("report:" + reporterId, MAX_REPORTS_PER_HOUR, Duration.ofHours(1)) > 0) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
        }

        String details = req.details() == null || req.details().isBlank() ? null : req.details().trim();
        if (req.reason() == ReportReason.OTHER && details == null) {
            throw new BusinessException(ErrorCode.REPORT_DETAILS_REQUIRED);
        }

        // Nội dung phải tồn tại và người báo cáo xem được (404 nếu không, giống khi mở bài)
        UUID ownerId = switch (req.targetType()) {
            case POST -> postQueryApi.requireViewablePost(reporterId, req.targetId()).authorId();
            case USER -> {
                if (userQueryApi.findSummary(req.targetId()).isEmpty()) {
                    throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
                }
                yield req.targetId();
            }
        };

        if (reporterId.equals(ownerId)) {
            throw new BusinessException(ErrorCode.REPORT_OWN_CONTENT);
        }

        if (reportRepository.existsByReporterIdAndTargetTypeAndTargetId(reporterId, req.targetType(), req.targetId())) {
            return;
        }

        reportRepository.save(Report.builder()
                .reporterId(reporterId)
                .targetType(req.targetType())
                .targetId(req.targetId())
                .targetOwnerId(ownerId)
                .reason(req.reason())
                .details(details)
                .build());
    }

    @Override
    public Page<ReportResponse> list(ReportStatus status, Pageable pageable) {
        return reportRepository.findByStatusOrderByCreatedAtDesc(status, pageable).map(ReportResponse::from);
    }

    @Override
    @Transactional
    public ReportResponse updateStatus(UUID reportId, UUID adminId, ReportStatus status) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        report.setStatus(status);
        if (status == ReportStatus.OPEN) {
            report.setHandledBy(null);
            report.setHandledAt(null);
        } else {
            report.setHandledBy(adminId);
            report.setHandledAt(Instant.now());
        }
        return ReportResponse.from(report);
    }
}