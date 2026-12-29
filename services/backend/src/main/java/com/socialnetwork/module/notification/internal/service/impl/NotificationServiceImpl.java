package com.socialnetwork.module.notification.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.pagination.TimeIdCursor;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.notification.internal.dto.response.NotificationActorResponse;
import com.socialnetwork.module.notification.internal.dto.response.NotificationResponse;
import com.socialnetwork.module.notification.internal.entity.Notification;
import com.socialnetwork.module.notification.internal.entity.NotificationType;
import com.socialnetwork.module.notification.realtime.NotificationDispatcher;
import com.socialnetwork.module.notification.internal.repository.NotificationRepository;
import com.socialnetwork.module.notification.internal.service.NotificationService;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.user.api.UserAccountStateApi;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationServiceImpl implements NotificationService {

    private static final int MAX_PAGE = 50;
    private static final int MAX_CONTENT = 500;

    private final NotificationRepository notificationRepository;
    private final UserQueryApi userQueryApi;
    private final FileQueryApi fileQueryApi;
    private final GraphQueryApi graphQueryApi;
    private final NotificationDispatcher dispatcher;
    private final UserAccountStateApi accountState;

    // ============================================================
    // TẠO / GOM
    // ============================================================

    @Override
    @Transactional
    public void notify(UUID recipientId, UUID actorId, NotificationType type, UUID referenceId) {
        if (recipientId == null || actorId == null || recipientId.equals(actorId)) {
            return;
        }
        // Người nhận đã tắt nhóm thông báo này trong Cài đặt
        if (type.category() != null && accountState.mutesNotification(recipientId, type.category())) {
            return;
        }

        boolean blocked = graphQueryApi.findFriendshipStatus(recipientId, actorId)
                .filter(s -> s == FriendshipStatus.BLOCKED)
                .isPresent();
        if (blocked) {
            return;
        }

        UserSummary actor = userQueryApi.findSummaries(List.of(actorId)).get(actorId);
        if (actor == null) {
            return; // user đã bị xoá
        }

        // Gom: thay dòng chưa đọc cũ bằng dòng mới (lên đầu danh sách, giữ số người)
        int actorCount = 1;
        if (type.groupable()) {
            Optional<Notification> group = notificationRepository
                    .findFirstByRecipientIdAndTypeAndReferenceIdAndReadFalseOrderByCreatedAtDesc(
                            recipientId, type, referenceId);
            if (group.isPresent()) {
                Notification old = group.get();
                actorCount = old.getActorId().equals(actorId) ? old.getActorCount() : old.getActorCount() + 1;
                notificationRepository.deleteUnreadGroup(recipientId, type, referenceId);
            }
        }

        Notification saved = notificationRepository.save(Notification.builder()
                .recipientId(recipientId)
                .actorId(actorId)
                .type(type)
                .referenceId(referenceId)
                .actorCount(actorCount)
                .content(truncate(NotificationText.of(type, displayName(actor), actorCount)))
                .read(false)
                .build());

        long unread = notificationRepository.countByRecipientIdAndReadFalse(recipientId);
        dispatcher.afterCommit(recipientId, toResponse(saved, actor), unread);
    }

    // ============================================================
    // ĐỌC
    // ============================================================

    @Override
    public CursorPage<NotificationResponse> getNotifications(UUID me, String cursor, int size) {
        int limit = Math.max(1, Math.min(size, MAX_PAGE));
        TimeIdCursor.Position pos = TimeIdCursor.decode(cursor);

        List<Notification> rows = notificationRepository.findPage(
                me, pos.createdAt(), pos.id(), PageRequest.of(0, limit + 1));

        boolean hasNext = rows.size() > limit;
        List<Notification> page = hasNext ? rows.subList(0, limit) : rows;
        if (page.isEmpty()) {
            return new CursorPage<>(List.of(), null, false);
        }

        Map<UUID, UserSummary> actors = userQueryApi.findSummaries(
                page.stream().map(Notification::getActorId).distinct().toList());

        List<NotificationResponse> items = page.stream()
                .map(n -> toResponse(n, actors.get(n.getActorId())))
                .toList();

        Notification last = page.get(page.size() - 1);
        String next = hasNext ? TimeIdCursor.encode(last.getCreatedAt(), last.getId()) : null;
        return new CursorPage<>(items, next, hasNext);
    }

    @Override
    public long getUnreadCount(UUID me) {
        return notificationRepository.countByRecipientIdAndReadFalse(me);
    }

    // ============================================================
    // ĐÁNH DẤU ĐÃ ĐỌC
    // ============================================================

    @Override
    @Transactional
    public void markAsRead(UUID me, UUID notificationId) {
        // 0 dòng = không tồn tại hoặc không phải của mình → 404 chung
        if (notificationRepository.markRead(notificationId, me) == 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        dispatcher.unreadChanged(me, notificationRepository.countByRecipientIdAndReadFalse(me));
    }

    @Override
    @Transactional
    public int markAllAsRead(UUID me) {
        int updated = notificationRepository.markAllAsRead(me);
        dispatcher.unreadChanged(me, 0);
        return updated;
    }

    @Override
    @Transactional
    public void removeBetween(UUID a, UUID b) {
        notificationRepository.deleteBetween(a, b);
        dispatcher.unreadChanged(a, notificationRepository.countByRecipientIdAndReadFalse(a));
        dispatcher.unreadChanged(b, notificationRepository.countByRecipientIdAndReadFalse(b));
    }

    // ============================================================
    // HELPERS
    // ============================================================

    private NotificationResponse toResponse(Notification n, UserSummary actor) {
        NotificationActorResponse actorResponse = actor == null
                ? new NotificationActorResponse(n.getActorId(), null, null, null)
                : new NotificationActorResponse(
                actor.userId(), actor.username(), actor.fullName(), fileQueryApi.urlOf(actor.avatarFileId()));

        return NotificationResponse.builder()
                .id(n.getId())
                .type(n.getType())
                .actor(actorResponse)
                .actorCount(n.getActorCount())
                .referenceId(n.getReferenceId())
                .content(n.getContent())
                .read(n.isRead())
                .createdAt(n.getCreatedAt())
                .build();
    }

    private static String displayName(UserSummary u) {
        return u.fullName() != null && !u.fullName().isBlank() ? u.fullName() : u.username();
    }

    private static String truncate(String s) {
        return s.length() <= MAX_CONTENT ? s : s.substring(0, MAX_CONTENT - 1) + "…";
    }
}