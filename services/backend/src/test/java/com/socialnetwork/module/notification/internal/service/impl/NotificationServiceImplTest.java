package com.socialnetwork.module.notification.internal.service.impl;

import com.socialnetwork.module.user.api.UserAccountStateApi;
import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.notification.internal.dto.response.NotificationResponse;
import com.socialnetwork.module.notification.internal.entity.Notification;
import com.socialnetwork.module.notification.internal.entity.NotificationType;
import com.socialnetwork.module.notification.internal.repository.NotificationRepository;
import com.socialnetwork.module.notification.realtime.NotificationDispatcher;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock private NotificationRepository repo;
    @Mock private UserQueryApi userQueryApi;
    @Mock private FileQueryApi fileQueryApi;
    @Mock private GraphQueryApi graphQueryApi;
    @Mock private NotificationDispatcher dispatcher;
    @Mock private UserAccountStateApi accountState;

    @InjectMocks private NotificationServiceImpl service;

    private UUID me;
    private UUID actor;
    private UUID postId;

    @BeforeEach
    void setUp() {
        me = UUID.randomUUID();
        actor = UUID.randomUUID();
        postId = UUID.randomUUID();
    }

    private void givenActor(UUID id, String fullName) {
        when(userQueryApi.findSummaries(List.of(id)))
                .thenReturn(Map.of(id, new UserSummary(id, "u" + id.toString().substring(0, 4), fullName, null)));
    }

    private void givenSaveAssignsId() {
        when(repo.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(UUID.randomUUID());
            n.setCreatedAt(Instant.now());
            return n;
        });
    }

    private Notification existingGroup(UUID lastActor, int count) {
        return Notification.builder()
                .id(UUID.randomUUID())
                .recipientId(me)
                .actorId(lastActor)
                .type(NotificationType.POST_REACTION)
                .referenceId(postId)
                .actorCount(count)
                .content("x")
                .build();
    }

    @Test
    @DisplayName("Tự tác động lên chính mình -> không tạo gì")
    void notify_Self_Ignored() {
        service.notify(me, me, NotificationType.POST_REACTION, postId);
        verifyNoInteractions(repo, dispatcher, userQueryApi);
    }

    @Test
    @DisplayName("Đang chặn nhau -> không tạo")
    void notify_Blocked_Ignored() {
        when(graphQueryApi.findFriendshipStatus(me, actor)).thenReturn(Optional.of(FriendshipStatus.BLOCKED));

        service.notify(me, actor, NotificationType.FRIEND_REQUEST, actor);

        verify(repo, never()).save(any());
        verifyNoInteractions(dispatcher);
    }

    @Test
    @DisplayName("Lời mời kết bạn -> tạo mới, đẩy realtime kèm số chưa đọc")
    void notify_FriendRequest_CreatesAndDispatches() {
        givenActor(actor, "An");
        givenSaveAssignsId();
        when(repo.countByRecipientIdAndReadFalse(me)).thenReturn(3L);

        service.notify(me, actor, NotificationType.FRIEND_REQUEST, actor);

        verify(repo).save(argThat(n -> n.getRecipientId().equals(me)
                && n.getActorCount() == 1
                && n.getContent().equals("An đã gửi cho bạn lời mời kết bạn.")));
        verify(repo, never()).findFirstByRecipientIdAndTypeAndReferenceIdAndReadFalseOrderByCreatedAtDesc(any(), any(), any());
        verify(dispatcher).afterCommit(eq(me),
                argThat((NotificationResponse r) -> r.getType() == NotificationType.FRIEND_REQUEST
                        && "An".equals(r.getActor().fullName())),
                eq(3L));
    }

    @Test
    @DisplayName("Cảm xúc: người MỚI -> gom vào nhóm chưa đọc, tăng số người")
    void notify_Reaction_GroupsNewActor() {
        Notification old = existingGroup(UUID.randomUUID(), 2);
        when(repo.findFirstByRecipientIdAndTypeAndReferenceIdAndReadFalseOrderByCreatedAtDesc(
                me, NotificationType.POST_REACTION, postId)).thenReturn(Optional.of(old));
        givenActor(actor, "Bình");
        givenSaveAssignsId();

        service.notify(me, actor, NotificationType.POST_REACTION, postId);

        verify(repo).deleteUnreadGroup(me, NotificationType.POST_REACTION, postId);
        verify(repo).save(argThat(n -> n.getActorCount() == 3
                && n.getActorId().equals(actor)
                && n.getContent().equals("Bình và 2 người khác đã bày tỏ cảm xúc về bài viết của bạn.")));
    }

    @Test
    @DisplayName("Cảm xúc: CÙNG người như lần trước -> không tăng số người")
    void notify_Reaction_SameActorKeepsCount() {
        Notification old = existingGroup(actor, 2);
        when(repo.findFirstByRecipientIdAndTypeAndReferenceIdAndReadFalseOrderByCreatedAtDesc(
                me, NotificationType.POST_REACTION, postId)).thenReturn(Optional.of(old));
        givenActor(actor, "Bình");
        givenSaveAssignsId();

        service.notify(me, actor, NotificationType.POST_REACTION, postId);

        verify(repo).save(argThat(n -> n.getActorCount() == 2));
    }

    @Test
    @DisplayName("Actor đã bị xoá -> bỏ qua")
    void notify_ActorMissing_Ignored() {
        when(userQueryApi.findSummaries(List.of(actor))).thenReturn(Map.of());

        service.notify(me, actor, NotificationType.NEW_FOLLOWER, actor);

        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("Đánh dấu đã đọc thông báo không phải của mình -> 404, không đẩy gì")
    void markAsRead_NotMine_404() {
        UUID id = UUID.randomUUID();
        when(repo.markRead(id, me)).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.markAsRead(me, id));

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
        verifyNoInteractions(dispatcher);
    }

    @Test
    @DisplayName("Đánh dấu đã đọc -> đẩy số chưa đọc mới cho các tab khác")
    void markAsRead_PushesUnread() {
        UUID id = UUID.randomUUID();
        when(repo.markRead(id, me)).thenReturn(1);
        when(repo.countByRecipientIdAndReadFalse(me)).thenReturn(4L);

        service.markAsRead(me, id);

        verify(dispatcher).unreadChanged(me, 4L);
    }

    @Test
    @DisplayName("Đọc tất cả -> đẩy 0")
    void markAllAsRead_PushesZero() {
        when(repo.markAllAsRead(me)).thenReturn(5);

        assertEquals(5, service.markAllAsRead(me));
        verify(dispatcher).unreadChanged(me, 0L);
    }

    @Test
    @DisplayName("Danh sách: lấy dư 1 để biết còn trang, ghép actor theo lô")
    void getNotifications_HasNext() {
        Instant base = Instant.parse("2026-12-20T10:00:00Z");
        List<Notification> rows = List.of(0, 1, 2).stream().map(i -> {
            Notification n = Notification.builder()
                    .id(UUID.randomUUID()).recipientId(me).actorId(actor)
                    .type(NotificationType.NEW_FOLLOWER).referenceId(actor).content("c").build();
            n.setCreatedAt(base.minusSeconds(i * 60L));
            return n;
        }).toList();

        when(repo.findPage(eq(me), any(), any(), any())).thenReturn(rows);
        when(userQueryApi.findSummaries(List.of(actor)))
                .thenReturn(Map.of(actor, new UserSummary(actor, "an", "An", null)));

        CursorPage<NotificationResponse> page = service.getNotifications(me, null, 2);

        assertEquals(2, page.items().size());
        assertTrue(page.hasNext());
        assertNotNull(page.nextCursor());
        assertEquals("An", page.items().get(0).getActor().fullName());
    }
}