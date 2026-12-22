import { useEffect } from "react";
import { router, type Href } from "expo-router";
import * as Notifications from "expo-notifications";
import { useNotificationSocket, wsUrlFrom } from "@social/shared";

import { API_URL, notification } from "../api/client";
import { session } from "../auth/session";
import { registerForPush } from "./push";

const WS_URL = wsUrlFrom(API_URL);

// Khai báo ngoài component để hàm ổn định (không làm WebSocket kết nối lại mỗi lần render)
const getToken = () => session.getAccessToken();
const refreshSession = () => {
  void notification.service.unreadCount().catch(() => {});
};

let handledResponseId: string | null = null;

/** Gắn 1 lần trong (app)/_layout: WebSocket, đăng ký push, badge icon app, mở màn khi bấm push */
export function NotificationSetup() {
  const { data: unread = 0 } = notification.useUnreadCount();
  const markRead = notification.useMarkRead();
  const lastResponse = Notifications.useLastNotificationResponse();

  useNotificationSocket({
    url: WS_URL,
    enabled: true,
    getToken,
    reactNative: true,
    onAuthError: refreshSession,
  });

  useEffect(() => {
    void registerForPush();
  }, []);

  useEffect(() => {
    void Notifications.setBadgeCountAsync(unread).catch(() => {});
  }, [unread]);

  // Bấm vào push (kể cả khi app đang tắt) → mở đúng màn
  useEffect(() => {
    if (!lastResponse) return;
    const id = lastResponse.notification.request.identifier;
    if (id === handledResponseId) return;
    handledResponseId = id;

    const data = lastResponse.notification.request.content.data as
      | { url?: string; notificationId?: string }
      | undefined;
    if (data?.notificationId) markRead.mutate(data.notificationId);
    if (data?.url) router.push(data.url as Href);
  }, [lastResponse, markRead]);

  return null;
}