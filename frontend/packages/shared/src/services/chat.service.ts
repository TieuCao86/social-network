import type { ApiClient } from "../api/api-client";
import type { CursorPage } from "../types/api";
import type { ChatMessageResponse, ConversationResponse } from "../types/chat";

export const createChatService = (client: ApiClient) => ({
  getConversations: (cursor?: string | null, size = 20) =>
    client.get<CursorPage<ConversationResponse>>("/api/chat/conversations", {
      params: { cursor: cursor ?? undefined, size },
    }),

  /** Mở (chưa có thì tạo) cuộc trò chuyện với 1 người */
  open: (userId: string) =>
    client.post<ConversationResponse>("/api/chat/conversations", { userId }),

  getConversation: (conversationId: string) =>
    client.get<ConversationResponse>(`/api/chat/conversations/${conversationId}`),

  /** Mới nhất trước; cursor để lấy tin cũ hơn */
  getMessages: (conversationId: string, cursor?: string | null, size = 30) =>
    client.get<CursorPage<ChatMessageResponse>>(`/api/chat/conversations/${conversationId}/messages`, {
      params: { cursor: cursor ?? undefined, size },
    }),

  send: (conversationId: string, content: string) =>
    client.post<ChatMessageResponse>(`/api/chat/conversations/${conversationId}/messages`, { content }),

  markRead: (conversationId: string) =>
    client.post<null>(`/api/chat/conversations/${conversationId}/read`),

  getUnreadCount: () => client.get<number>("/api/chat/unread-count"),
});
