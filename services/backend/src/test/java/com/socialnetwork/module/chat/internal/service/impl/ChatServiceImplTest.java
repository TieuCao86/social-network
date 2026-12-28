package com.socialnetwork.module.chat.internal.service.impl;

import com.socialnetwork.module.user.api.UserAccountStateApi;
import com.socialnetwork.module.chat.internal.presence.PresenceTracker;
import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.chat.internal.dto.response.ChatSocketMessage;
import com.socialnetwork.module.chat.internal.dto.response.MessageResponse;
import com.socialnetwork.module.chat.internal.entity.ChatMessage;
import com.socialnetwork.module.chat.internal.entity.Conversation;
import com.socialnetwork.module.chat.internal.realtime.ChatDispatcher;
import com.socialnetwork.module.chat.internal.repository.ChatMessageRepository;
import com.socialnetwork.module.chat.internal.repository.ConversationRepository;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserPrivacy;
import com.socialnetwork.module.user.api.UserSummary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceImplTest {

    @Mock ConversationRepository conversationRepository;
    @Mock ChatMessageRepository messageRepository;
    @Mock UserQueryApi userQueryApi;
    @Mock GraphQueryApi graphQueryApi;
    @Mock FileQueryApi fileQueryApi;
    @Mock ChatDispatcher dispatcher;
    @Mock UserAccountStateApi accountState;
    @Mock PresenceTracker presence;

    @InjectMocks ChatServiceImpl service;

    private final UUID me = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    private Conversation conversation() {
        UUID[] pair = Conversation.orderedPair(me, other);
        Conversation c = Conversation.builder().userA(pair[0]).userB(pair[1]).build();
        c.setId(UUID.randomUUID());
        return c;
    }

    @Test
    void orderedPair_isSymmetric() {
        assertThat(Conversation.orderedPair(me, other)).containsExactly(Conversation.orderedPair(other, me));
    }

    @Test
    void open_rejectsSelf() {
        assertThatThrownBy(() -> service.openConversation(me, me))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CANNOT_MESSAGE_SELF);
    }

    @Test
    void open_rejectsBlockedUser() {
        when(userQueryApi.findSummary(other)).thenReturn(Optional.of(new UserSummary(other, "b", "B", null)));
        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of(other));

        assertThatThrownBy(() -> service.openConversation(me, other))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_BLOCKED);
    }

    @Test
    void open_reusesExistingConversation() {
        Conversation c = conversation();
        when(userQueryApi.findSummary(other)).thenReturn(Optional.of(new UserSummary(other, "b", "B", null)));
        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());
        when(conversationRepository.findByUserAAndUserB(c.getUserA(), c.getUserB())).thenReturn(Optional.of(c));
        when(userQueryApi.findSummaries(any())).thenReturn(Map.of(other, new UserSummary(other, "b", "B", null)));

        var res = service.openConversation(me, other);

        assertThat(res.conversationId()).isEqualTo(c.getId());
        assertThat(res.peer().userId()).isEqualTo(other);
        verify(conversationRepository, never()).saveAndFlush(any());
    }

    @Test
    void getMessages_notMemberIs404() {
        Conversation c = Conversation.builder().userA(UUID.randomUUID()).userB(UUID.randomUUID()).build();
        c.setId(UUID.randomUUID());
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.getMessages(me, c.getId(), null, 20))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    void send_updatesConversationAndNotifiesBoth() {
        Conversation c = conversation();
        Instant now = Instant.now();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());
        when(messageRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            m.setCreatedAt(now);
            return m;
        });

        MessageResponse res = service.sendMessage(me, c.getId(), "  chào bạn  ", null);

        assertThat(res.content()).isEqualTo("chào bạn");
        assertThat(c.getLastMessageAt()).isEqualTo(now);
        assertThat(c.getLastSenderId()).isEqualTo(me);
        assertThat(c.readAtOf(me)).isEqualTo(now);
        ArgumentCaptor<ChatSocketMessage> msg = ArgumentCaptor.forClass(ChatSocketMessage.class);
        verify(dispatcher).afterCommit(msg.capture(), eq(other), eq(me));
        assertThat(msg.getValue().type()).isEqualTo("MESSAGE");
    }

    @Test
    void markRead_skipsWhenAlreadyRead() {
        Conversation c = conversation();
        Instant t = Instant.now();
        c.setLastMessageAt(t);
        c.markReadBy(me, t);
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));

        service.markRead(me, c.getId());

        verifyNoInteractions(dispatcher);
    }

    @Test
    void markRead_sendsReadReceiptToPeer() {
        Conversation c = conversation();
        Instant t = Instant.now();
        c.setLastMessageAt(t);
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));

        service.markRead(me, c.getId());

        assertThat(c.readAtOf(me)).isEqualTo(t);
        verify(dispatcher).afterCommit(argThat(m -> "READ".equals(m.type()) && me.equals(m.userId())), eq(other), eq(me));
    }

    @Test
    void typing_ignoresNonMember() {
        Conversation c = Conversation.builder().userA(UUID.randomUUID()).userB(UUID.randomUUID()).build();
        c.setId(UUID.randomUUID());
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));

        service.typing(me, c.getId(), true);

        verifyNoInteractions(dispatcher);
    }

    @Test
    void send_rejectsWhenPeerOnlyAcceptsFriends() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());
        when(accountState.findPrivacy(other)).thenReturn(new UserPrivacy("FRIENDS", true, true));
        when(graphQueryApi.findFriendIds(other)).thenReturn(java.util.List.of());

        assertThatThrownBy(() -> service.sendMessage(me, c.getId(), "hi", null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_NOT_ALLOWED);
        verify(messageRepository, never()).saveAndFlush(any());
    }

    @Test
    void send_rejectsEmptyMessage() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());

        assertThatThrownBy(() -> service.sendMessage(me, c.getId(), "   ", null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_MESSAGE_EMPTY);
    }

    @Test
    void recall_onlySenderAndUpdatesPreview() {
        Conversation c = conversation();
        Instant t = Instant.now();
        c.setLastMessageAt(t);
        c.setLastSenderId(me);
        ChatMessage m = ChatMessage.builder().conversationId(c.getId()).senderId(me).content("oops").build();
        m.setId(UUID.randomUUID());
        m.setCreatedAt(t);
        when(messageRepository.findById(m.getId())).thenReturn(Optional.of(m));
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));

        service.recall(me, m.getId());

        assertThat(m.getRecalledAt()).isNotNull();
        assertThat(m.getContent()).isNull();
        assertThat(c.getLastMessagePreview()).isEqualTo(ChatServiceImpl.RECALLED_PREVIEW);
        verify(dispatcher).afterCommit(argThat(x -> "RECALL".equals(x.type())), eq(other), eq(me));

        assertThatThrownBy(() -> service.recall(other, m.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FORBIDDEN);
    }
}
