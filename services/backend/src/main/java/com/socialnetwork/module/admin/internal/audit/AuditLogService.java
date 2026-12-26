package com.socialnetwork.module.admin.internal.audit;

import com.socialnetwork.module.admin.api.AuditLogApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService implements AuditLogApi {

    static final int MAX_DETAIL = 1000;

    private final AuditLogRepository repository;

    /** Transaction riêng: thao tác chính lỗi/rollback thì vẫn không mất dấu vết đã ghi trước đó, và ngược lại */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID actorId, String action, String targetType, String targetId, String detail) {
        try {
            repository.save(AuditLog.builder()
                    .actorId(actorId)
                    .action(cut(action, 50))
                    .targetType(cut(targetType, 30))
                    .targetId(cut(targetId, 64))
                    .detail(cut(detail, MAX_DETAIL))
                    .build());
        } catch (Exception ex) {
            log.error("Không ghi được nhật ký quản trị {} {}: {}", action, targetId, ex.getMessage());
        }
    }

    static String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
