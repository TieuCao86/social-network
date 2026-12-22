import type { ApiClient } from "../api/api-client";
import { unwrap, unwrapVoid } from "../api/unwrap";
import type { CursorPage } from "../types/api";
import type { NotificationResponse, PushPlatform } from "../types/notification";

export const createNotificationService = (client: ApiClient) => ({
  list: (cursor: string | null, size = 15) =>
    unwrap(
      client.get<CursorPage<NotificationResponse>>("/api/notifications", {
        params: { cursor: cursor ?? undefined, size },
      }),
    ),

  unreadCount: () => unwrap(client.get<number>("/api/notifications/unread-count")),

  markRead: (id: string) =>
    unwrapVoid(client.patch<null>(`/api/notifications/${id}/read`), "Không thể đánh dấu đã đọc"),

  markAllRead: () => unwrap(client.patch<number>("/api/notifications/read-all")),

  registerPushToken: (token: string, platform: PushPlatform) =>
    unwrapVoid(client.post<null>("/api/notifications/push-tokens", { token, platform }), "Không thể đăng ký thiết bị"),

  unregisterPushToken: (token: string) =>
    unwrapVoid(client.delete<null>("/api/notifications/push-tokens", { params: { token } }), "Không thể huỷ thiết bị"),
});