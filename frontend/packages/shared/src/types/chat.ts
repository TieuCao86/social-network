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
  /** null nếu chỉ có ảnh hoặc đã thu hồi */
  content: string | null;
  imageUrl?: string | null;
  recalled?: boolean;
  createdAt: string;
}

export interface PresenceResponse {
  userId: string;
  online: boolean;
  /** Lần cuối rời đi; null nếu chưa biết */
  lastSeenAt: string | null;
}

/** Gói tin từ /user/queue/messages */
export type ChatSocketMessage =
  | { type: "MESSAGE"; conversationId: string; message: ChatMessageResponse }
  | { type: "READ"; conversationId: string; userId: string; readAt: string }
  | { type: "TYPING"; conversationId: string; userId: string; typing: boolean }
  | { type: "RECALL"; conversationId: string; messageId: string };
