package com.socialnetwork.module.chat.internal.service;

import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.module.chat.internal.dto.response.ConversationResponse;
import com.socialnetwork.module.chat.internal.dto.response.MessageResponse;

import java.util.UUID;

public interface ChatService {

    CursorPage<ConversationResponse> getConversations(UUID me, String cursor, int size);

    /** Lấy cuộc trò chuyện với userId, chưa có thì tạo */
    ConversationResponse openConversation(UUID me, UUID userId);

    ConversationResponse getConversation(UUID me, UUID conversationId);

    CursorPage<MessageResponse> getMessages(UUID me, UUID conversationId, String cursor, int size);

    MessageResponse sendMessage(UUID me, UUID conversationId, String content);

    void markRead(UUID me, UUID conversationId);

    long getUnreadConversationCount(UUID me);

    /** Chuyển trạng thái "đang nhập" cho người kia (không lưu DB) */
    void typing(UUID me, UUID conversationId, boolean typing);
}
