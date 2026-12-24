package com.socialnetwork.module.moderation.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.ratelimit.RateLimiter;
import com.socialnetwork.module.moderation.internal.dto.request.ReportCreateRequest;
import com.socialnetwork.module.moderation.internal.entity.Report;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportReason;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportStatus;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportTargetType;
import com.socialnetwork.module.moderation.internal.repository.ReportRepository;
import com.socialnetwork.module.post.api.PostQueryApi;
import com.socialnetwork.module.post.api.PostRef;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportServiceImplTest {

    @Mock private ReportRepository reportRepository;
    @Mock private PostQueryApi postQueryApi;
    @Mock private UserQueryApi userQueryApi;
    @Mock private RateLimiter rateLimiter;

    @InjectMocks private ReportServiceImpl service;

    private final UUID me = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final UUID postId = UUID.randomUUID();

    private static ReportCreateRequest req(ReportTargetType type, UUID id, ReportReason reason, String details) {
        return new ReportCreateRequest(type, id, reason, details);
    }

    @Test
    @DisplayName("Báo cáo bài của người khác: lưu kèm tác giả bài")
    void create_Post_SavesWithOwner() {
        when(postQueryApi.requireViewablePost(me, postId)).thenReturn(new PostRef(postId, other));

        service.create(me, req(ReportTargetType.POST, postId, ReportReason.SPAM, "  link lạ  "));

        ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(saved.capture());
        assertEquals(me, saved.getValue().getReporterId());
        assertEquals(other, saved.getValue().getTargetOwnerId());
        assertEquals(ReportReason.SPAM, saved.getValue().getReason());
        assertEquals("link lạ", saved.getValue().getDetails());
        assertEquals(ReportStatus.OPEN, saved.getValue().getStatus());
    }

    @Test
    @DisplayName("Báo cáo bài của chính mình → lỗi, không lưu")
    void create_OwnPost_Rejected() {
        when(postQueryApi.requireViewablePost(me, postId)).thenReturn(new PostRef(postId, me));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(me, req(ReportTargetType.POST, postId, ReportReason.SPAM, null)));

        assertEquals(ErrorCode.REPORT_OWN_CONTENT, ex.getErrorCode());
        verify(reportRepository, never()).save(any());
    }

    @Test
    @DisplayName("Báo cáo người không tồn tại → 404")
    void create_UserNotFound() {
        when(userQueryApi.findSummary(other)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(me, req(ReportTargetType.USER, other, ReportReason.SCAM, null)));

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("Đã báo cáo rồi → thành công nhưng không tạo bản trùng")
    void create_Duplicate_NoSecondRow() {
        when(userQueryApi.findSummary(other)).thenReturn(Optional.of(new UserSummary(other, "u", "U", null)));
        when(reportRepository.existsByReporterIdAndTargetTypeAndTargetId(me, ReportTargetType.USER, other))
                .thenReturn(true);

        assertDoesNotThrow(() -> service.create(me, req(ReportTargetType.USER, other, ReportReason.SCAM, null)));
        verify(reportRepository, never()).save(any());
    }

    @Test
    @DisplayName("Lý do 'Khác' mà không mô tả → lỗi")
    void create_OtherWithoutDetails_Rejected() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(me, req(ReportTargetType.USER, other, ReportReason.OTHER, "   ")));

        assertEquals(ErrorCode.REPORT_DETAILS_REQUIRED, ex.getErrorCode());
        verifyNoInteractions(userQueryApi, reportRepository);
    }

    @Test
    @DisplayName("Báo cáo quá nhiều trong 1 giờ → 429")
    void create_RateLimited() {
        when(rateLimiter.hit(eq("report:" + me), anyInt(), any())).thenReturn(120L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(me, req(ReportTargetType.POST, postId, ReportReason.SPAM, null)));

        assertEquals(ErrorCode.TOO_MANY_REQUESTS, ex.getErrorCode());
        verifyNoInteractions(postQueryApi, reportRepository);
    }
}