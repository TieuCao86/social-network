import type { Client } from "@stomp/stompjs";
import { useSyncExternalStore } from "react";

import type { ChatSocketMessage } from "../types/chat";

/**
 * Cầu nối giữa kết nối STOMP (mở trong useNotificationSocket) và phần chat.
 * Dùng chung 1 kết nối WebSocket cho cả thông báo lẫn tin nhắn.
 */
export type ChatSocketEvent = ChatSocketMessage | { type: "CONNECTED" };

let active: Client | null = null;
const listeners = new Set<(e: ChatSocketEvent) => void>();

const emit = (e: ChatSocketEvent) => listeners.forEach((l) => l(e));

/** Gọi trong onConnect của STOMP client */
export function attachChatSocket(client: Client) {
  active = client;
  client.subscribe("/user/queue/messages", (msg) => {
    try {
      emit(JSON.parse(msg.body) as ChatSocketMessage);
    } catch {
      /* bỏ qua gói hỏng */
    }
  });
  emit({ type: "CONNECTED" });
}

/** Gọi khi huỷ client */
export function detachChatSocket(client: Client) {
  if (active === client) active = null;
}

export function subscribeChatSocket(listener: (e: ChatSocketEvent) => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

/** Báo người kia mình đang nhập / đã ngừng. Mất kết nối thì bỏ qua. */
export function sendTyping(conversationId: string, typing: boolean) {
  if (!active?.connected) return;
  active.publish({
    destination: "/app/chat.typing",
    body: JSON.stringify({ conversationId, typing }),
  });
}

// ---------------------------------------------------------------- "đang nhập..."

/** Tự tắt sau ngần này ms nếu không nhận được typing=false (người kia đóng tab, rớt mạng...) */
const TYPING_TTL = 6000;

const typingTimers = new Map<string, ReturnType<typeof setTimeout>>();
const typingSubs = new Set<() => void>();
const notifyTyping = () => typingSubs.forEach((s) => s());

export function setPeerTyping(conversationId: string, typing: boolean) {
  const old = typingTimers.get(conversationId);
  if (old) clearTimeout(old);
  if (typing) {
    typingTimers.set(
      conversationId,
      setTimeout(() => {
        typingTimers.delete(conversationId);
        notifyTyping();
      }, TYPING_TTL),
    );
  } else {
    typingTimers.delete(conversationId);
  }
  notifyTyping();
}

/** true khi người kia trong cuộc trò chuyện đang nhập */
export function usePeerTyping(conversationId?: string | null): boolean {
  return useSyncExternalStore(
    (cb) => {
      typingSubs.add(cb);
      return () => {
        typingSubs.delete(cb);
      };
    },
    () => (conversationId ? typingTimers.has(conversationId) : false),
    () => false,
  );
}

// ---------------------------------------------------------------- cuộc trò chuyện đang mở

/** Có thể mở cùng lúc ở trang Tin nhắn và các cửa sổ chat nhỏ nên đếm số chỗ đang mở */
const openCounts = new Map<string, number>();

/** Gọi khi 1 khung chat hiện ra; trả về hàm gọi khi khung đóng. Tin đến ở khung đang mở không tăng số chưa đọc. */
export function markConversationOpen(id: string): () => void {
  openCounts.set(id, (openCounts.get(id) ?? 0) + 1);
  return () => {
    const n = (openCounts.get(id) ?? 1) - 1;
    if (n <= 0) openCounts.delete(id);
    else openCounts.set(id, n);
  };
}

export const isConversationOpen = (id: string) => openCounts.has(id);
