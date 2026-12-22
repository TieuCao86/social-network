import { useEffect, useRef } from "react";
import { Client, type IMessage } from "@stomp/stompjs";
import { useQueryClient, type QueryClient } from "@tanstack/react-query";

import { queryKeys } from "../constants/queryKeys";
import type { NotificationPages } from "../hooks/notification.hooks";
import type {
  NotificationResponse,
  NotificationSocketMessage,
} from "../types/notification";
import { isSameGroup } from "../utils/notification";

/** http://host:8080 -> ws://host:8080/ws */
export function wsUrlFrom(apiUrl: string): string {
  return apiUrl.replace(/^http/, "ws").replace(/\/+$/, "") + "/ws";
}

export interface NotificationSocketOptions {
  url: string;
  enabled: boolean;
  /** Mobile: lấy access token mới mỗi lần (re)connect. Web để trống (dùng cookie). PHẢI ổn định (khai báo ngoài component). */
  getToken?: () => Promise<string | null>;
  /** React Native cần 2 cờ tương thích của stompjs */
  reactNative?: boolean;
  /** Ví dụ: hiện toast trên web */
  onNotification?: (n: NotificationResponse) => void;
  /** CONNECT bị từ chối (thường do token hết hạn): gọi 1 API để interceptor refresh */
  onAuthError?: () => void;
}

function applyMessage(
  qc: QueryClient,
  { notification: n, unreadCount }: NotificationSocketMessage,
) {
  qc.setQueryData(queryKeys.notifications.unread(), unreadCount);

  if (!n) {
    // Đọc ở tab/thiết bị khác → tải lại danh sách để đồng bộ chấm "chưa đọc"
    qc.invalidateQueries({ queryKey: queryKeys.notifications.list() });
    return;
  }

  // Chèn lên đầu, bỏ bản cũ cùng id hoặc cùng nhóm gom chưa đọc
  qc.setQueryData<NotificationPages>(queryKeys.notifications.list(), (old) => {
    if (!old || old.pages.length === 0) return old;
    const keep = (x: NotificationResponse) =>
      x.id !== n.id && !(isSameGroup(x, n) && !x.read);
    const pages = old.pages.map((p) => ({ ...p, items: p.items.filter(keep) }));
    pages[0] = { ...pages[0], items: [n, ...pages[0].items] };
    return { ...old, pages };
  });

  // Dữ liệu liên quan đổi theo
  switch (n.type) {
    case "FRIEND_REQUEST":
    case "FRIEND_ACCEPTED":
    case "NEW_FOLLOWER":
      qc.invalidateQueries({ queryKey: queryKeys.relationships.all });
      qc.invalidateQueries({ queryKey: queryKeys.profiles.all });
      break;
    case "POST_REACTION":
    case "POST_COMMENT":
    case "COMMENT_REPLY":
      qc.invalidateQueries({ queryKey: queryKeys.posts.detail(n.referenceId) });
      qc.invalidateQueries({ predicate: (q) => q.queryKey[0] === "comments" });
      break;
  }
}

/** Gắn 1 lần ở gốc app (khi đã đăng nhập) */
export function useNotificationSocket({
  url,
  enabled,
  getToken,
  reactNative,
  onNotification,
  onAuthError,
}: NotificationSocketOptions) {
  const qc = useQueryClient();
  const onNotificationRef = useRef(onNotification);
  const onAuthErrorRef = useRef(onAuthError);

  useEffect(() => {
    onNotificationRef.current = onNotification;
    onAuthErrorRef.current = onAuthError;
  }, [onNotification, onAuthError]);

  useEffect(() => {
    if (!enabled) return;

    const client = new Client({
      brokerURL: url,
      reconnectDelay: 5000,
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      ...(reactNative
        ? { forceBinaryWSFrames: true, appendMissingNULLonIncoming: true }
        : {}),
      beforeConnect: async (c) => {
        if (getToken) {
          const token = await getToken();
          c.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {};
        }
      },
      onConnect: () => {
        client.subscribe("/user/queue/notifications", (msg: IMessage) => {
          const data = JSON.parse(msg.body) as NotificationSocketMessage;
          applyMessage(qc, data);
          if (data.notification) onNotificationRef.current?.(data.notification);
        });
        // Bù những gì lỡ trong lúc mất kết nối
        qc.invalidateQueries({ queryKey: queryKeys.notifications.all });
      },
      onStompError: () => onAuthErrorRef.current?.(),
    });

    client.activate();
    return () => {
      void client.deactivate();
    };
  }, [url, enabled, getToken, reactNative, qc]);
}
