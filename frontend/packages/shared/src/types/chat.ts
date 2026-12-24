export interface ChatPeer {
  userId: string;
  username: string | null;
  fullName: string | null;
  avatarUrl: string | null;
}

export interface ConversationResponse {
  conversationId: string;
  peer: ChatPeer;
  lastMessagePreview: string | null;
  lastSenderId: string | null;
  lastMessageAt: string | null;
  unreadCount: number;
  /** Lần cuối người kia mở cuộc trò chuyện: tin của mình có createdAt <= mốc này là "Đã xem" */
  peerReadAt: string | null;
}

export interface ChatMessageResponse {
  messageId: string;
  conversationId: string;
  senderId: string;
  content: string;
  createdAt: string;
}

/** Gói tin từ /user/queue/messages */
export type ChatSocketMessage =
  | { type: "MESSAGE"; conversationId: string; message: ChatMessageResponse }
  | { type: "READ"; conversationId: string; userId: string; readAt: string }
  | { type: "TYPING"; conversationId: string; userId: string; typing: boolean };
