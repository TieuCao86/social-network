package com.socialnetwork.module.notification.internal.cleanup;

import com.socialnetwork.module.notification.internal.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Xoá thông báo user nhận hoặc do user gây ra. */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationUserDataCleaner {

    private final NotificationRepository notificationRepository;

    @Transactional // tham gia transaction mới mà @ApplicationModuleListener đã mở
    public void purge(UUID userId) {
        int deleted = notificationRepository.deleteAllInvolving(userId);

        log.info("[notification] Đã xoá {} thông báo của user {}", deleted, userId);
    }
}
