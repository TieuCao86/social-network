package com.socialnetwork.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.modulith.events.CompletedEventPublications;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Bảo trì bảng event_publication:
 * <ul>
 *   <li>Mỗi 5 phút gửi lại event chưa xong quá 10 phút (listener lỗi, hoặc hàng đợi đầy lúc tải cao).
 *       Trước đây chỉ gửi lại khi khởi động lại app.</li>
 *   <li>Mỗi giờ xoá event đã xong quá 7 ngày, để bảng không phình mãi.</li>
 * </ul>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.events.cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class EventPublicationMaintenance {

    private static final Duration RESUBMIT_AFTER = Duration.ofMinutes(10);
    private static final Duration KEEP_COMPLETED = Duration.ofDays(7);

    private final ObjectProvider<IncompleteEventPublications> incomplete;
    private final ObjectProvider<CompletedEventPublications> completed;

    public EventPublicationMaintenance(ObjectProvider<IncompleteEventPublications> incomplete,
                                       ObjectProvider<CompletedEventPublications> completed) {
        this.incomplete = incomplete;
        this.completed = completed;
    }

    @Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT5M")
    public void resubmitStuck() {
        IncompleteEventPublications publications = incomplete.getIfAvailable();
        if (publications == null) {
            return;
        }
        try {
            publications.resubmitIncompletePublicationsOlderThan(RESUBMIT_AFTER);
        } catch (RuntimeException e) {
            log.warn("Gửi lại event chưa xong thất bại: {}", e.getMessage());
        }
    }

    @Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT1H")
    public void deleteOldCompleted() {
        CompletedEventPublications publications = completed.getIfAvailable();
        if (publications == null) {
            return;
        }
        try {
            publications.deletePublicationsOlderThan(KEEP_COMPLETED);
        } catch (RuntimeException e) {
            log.warn("Dọn bảng event_publication thất bại: {}", e.getMessage());
        }
    }
}
