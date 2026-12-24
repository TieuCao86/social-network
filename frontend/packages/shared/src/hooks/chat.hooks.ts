import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
  type InfiniteData,
  type QueryClient,
} from "@tanstack/react-query";
import { useEffect } from "react";

import type { ApiClient } from "../api/api-client";
import { unwrap, unwrapVoid } from "../api/unwrap";
import {
  getOpenConversation,
  setPeerTyping,
  subscribeChatSocket,
} from "../realtime/chatSocket";
import { createChatService } from "../services/chat.service";
import type { CursorPage } from "../types/api";
import type { ChatMessageResponse, ConversationResponse } from "../types/chat";

export const chatKeys = {
  all: ["chat"] as const,
  conversations: () => [...chatKeys.all, "conversations"] as const,
  conversation: (id: string) => [...chatKeys.all, "conversation", id] as const,
  messages: (id: string) => [...chatKeys.all, "messages", id] as const,
  unread: () => [...chatKeys.all, "unread"] as const,
};

type ConversationPages = InfiniteData<CursorPage<ConversationResponse>>;
type MessagePages = InfiniteData<CursorPage<ChatMessageResponse>>;

/** Tin đang gửi (chưa có id thật) mang id bắt đầu bằng "temp-" */
export const isPendingMessage = (m: ChatMessageResponse) => m.messageId.startsWith("temp-");

// ---------------------------------------------------------------- cập nhật cache

function patchConversation(
  qc: QueryClient,
  id: string,
  patch: (c: ConversationResponse) => ConversationResponse,
) {
  qc.setQueryData<ConversationResponse>(chatKeys.conversation(id), (c) => (c ? patch(c) : c));
  qc.setQueryData<ConversationPages>(chatKeys.conversations(), (old) =>
    old
      ? {
          ...old,
          pages: old.pages.map((p) => ({
            ...p,
            items: p.items.map((c) => (c.conversationId === id ? patch(c) : c)),
          })),
        }
      : old,
  );
}

/** Thêm tin vào đầu danh sách (mới nhất trước); bỏ qua nếu đã có */
function insertMessage(qc: QueryClient, m: ChatMessageResponse, replaceTempId?: string) {
  qc.setQueryData<MessagePages>(chatKeys.messages(m.conversationId), (old) => {
    if (!old || old.pages.length === 0) return old;
    const exists = old.pages.some((p) => p.items.some((x) => x.messageId === m.messageId));
    const pages = old.pages.map((p) => ({
      ...p,
      items: p.items.filter((x) => x.messageId !== replaceTempId),
    }));
    if (!exists) pages[0] = { ...pages[0], items: [m, ...pages[0].items] };
    return { ...old, pages };
  });
}

/** Đưa cuộc trò chuyện lên đầu với tin cuối mới */
function bumpConversation(qc: QueryClient, m: ChatMessageResponse) {
  let found = false;
  qc.setQueryData<ConversationPages>(chatKeys.conversations(), (old) => {
    if (!old || old.pages.length === 0) return old;
    let target: ConversationResponse | undefined;
    const pages = old.pages.map((p) => ({
      ...p,
      items: p.items.filter((c) => {
        if (c.conversationId === m.conversationId) {
          target = c;
          return false;
        }
        return true;
      }),
    }));
    if (!target) return old;
    found = true;
    const incoming = m.senderId === target.peer.userId;
    const updated: ConversationResponse = {
      ...target,
      lastMessagePreview: m.content.length > 120 ? `${m.content.slice(0, 120)}…` : m.content,
      lastSenderId: m.senderId,
      lastMessageAt: m.createdAt,
      unreadCount:
        incoming && getOpenConversation() !== m.conversationId ? target.unreadCount + 1 : target.unreadCount,
    };
    pages[0] = { ...pages[0], items: [updated, ...pages[0].items] };
    return { ...old, pages };
  });
  if (!found) qc.invalidateQueries({ queryKey: chatKeys.conversations() });
}

// ---------------------------------------------------------------- hooks

export const createChatHooks = (client: ApiClient) => {
  const service = createChatService(client);

  const useConversations = (size = 20) =>
    useInfiniteQuery({
      queryKey: chatKeys.conversations(),
      queryFn: ({ pageParam }) => unwrap(service.getConversations(pageParam, size)),
      initialPageParam: null as string | null,
      getNextPageParam: (last) => (last.hasNext ? last.nextCursor : undefined),
    });

  const useConversation = (id?: string | null) =>
    useQuery({
      queryKey: chatKeys.conversation(id ?? ""),
      queryFn: () => unwrap(service.getConversation(id!)),
      enabled: !!id,
    });

  const useMessages = (id?: string | null, size = 30) =>
    useInfiniteQuery({
      queryKey: chatKeys.messages(id ?? ""),
      queryFn: ({ pageParam }) => unwrap(service.getMessages(id!, pageParam, size)),
      initialPageParam: null as string | null,
      getNextPageParam: (last) => (last.hasNext ? last.nextCursor : undefined),
      enabled: !!id,
    });

  const useChatUnreadCount = (enabled = true) =>
    useQuery({
      queryKey: chatKeys.unread(),
      queryFn: () => unwrap(service.getUnreadCount()),
      enabled,
      staleTime: 30_000,
    });

  /** Mở (hoặc tạo) cuộc trò chuyện với 1 người, trả về ConversationResponse */
  const useOpenConversation = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: (userId: string) => unwrap(service.open(userId), "Không thể mở cuộc trò chuyện"),
      onSuccess: (c) => qc.setQueryData(chatKeys.conversation(c.conversationId), c),
    });
  };

  /** Gửi tin: hiện ngay bản tạm, có id thật thì thay */
  const useSendMessage = (conversationId: string, myId: string) => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: ({ content }: { content: string; tempId: string }) =>
        unwrap(service.send(conversationId, content), "Không gửi được tin nhắn"),
      onMutate: ({ content, tempId }) => {
        insertMessage(qc, {
          messageId: tempId,
          conversationId,
          senderId: myId,
          content,
          createdAt: new Date().toISOString(),
        });
      },
      onSuccess: (m, { tempId }) => {
        insertMessage(qc, m, tempId);
        bumpConversation(qc, m);
      },
      onError: (_e, { tempId }) => {
        qc.setQueryData<MessagePages>(chatKeys.messages(conversationId), (old) =>
          old
            ? {
                ...old,
                pages: old.pages.map((p) => ({ ...p, items: p.items.filter((x) => x.messageId !== tempId) })),
              }
            : old,
        );
      },
    });
  };

  const useMarkRead = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: (conversationId: string) => unwrapVoid(service.markRead(conversationId)),
      onMutate: (conversationId) => patchConversation(qc, conversationId, (c) => ({ ...c, unreadCount: 0 })),
      onSettled: () => qc.invalidateQueries({ queryKey: chatKeys.unread() }),
    });
  };

  /** Gắn 1 lần ở gốc app (cạnh useNotificationSocket): áp gói tin chat vào cache */
  const useChatRealtime = () => {
    const qc = useQueryClient();
    useEffect(
      () =>
        subscribeChatSocket((e) => {
          switch (e.type) {
            case "CONNECTED":
              // Bù những gì lỡ trong lúc mất kết nối
              qc.invalidateQueries({ queryKey: chatKeys.all });
              break;
            case "MESSAGE":
              insertMessage(qc, e.message);
              bumpConversation(qc, e.message);
              setPeerTyping(e.conversationId, false);
              qc.invalidateQueries({ queryKey: chatKeys.unread() });
              break;
            case "READ":
              patchConversation(qc, e.conversationId, (c) =>
                e.userId === c.peer.userId ? { ...c, peerReadAt: e.readAt } : { ...c, unreadCount: 0 },
              );
              qc.invalidateQueries({ queryKey: chatKeys.unread() });
              break;
            case "TYPING":
              setPeerTyping(e.conversationId, e.typing);
              break;
          }
        }),
      [qc],
    );
  };

  return {
    useConversations,
    useConversation,
    useMessages,
    useChatUnreadCount,
    useOpenConversation,
    useSendMessage,
    useMarkRead,
    useChatRealtime,
  };
};
