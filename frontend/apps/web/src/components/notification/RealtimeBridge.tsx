import { useCallback, useEffect, useState } from "react";
import { X } from "lucide-react";
import {
  useNotificationSocket,
  type NotificationResponse,
} from "@social/shared";

import {
  WS_CROSS_ORIGIN,
  WS_URL,
  getWsToken,
  notification,
  chat,
} from "../../api/client";
import { NotificationItem } from "./NotificationItem";

// CONNECT bị từ chối → gọi 1 API, interceptor sẽ refresh cookie; lần reconnect sau thành công
const refreshSession = () => {
  void notification.service.unreadCount().catch(() => {});
};

export function RealtimeBridge() {
  const [toast, setToast] = useState<NotificationResponse | null>(null);
  const { data: unread = 0 } = notification.useUnreadCount();
  chat.useChatRealtime();

  const onNotification = useCallback(
    (n: NotificationResponse) => setToast(n),
    [],
  );

  // Web dùng cookie HttpOnly nên không cần getToken
  useNotificationSocket({
    url: WS_URL,
    enabled: true,
    getToken: WS_CROSS_ORIGIN ? getWsToken : undefined,
    onNotification,
    onAuthError: refreshSession,
  });

  useEffect(() => {
    document.title = unread > 0 ? `(${unread}) ConnectHub` : "ConnectHub";
  }, [unread]);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 6000);
    return () => clearTimeout(t);
  }, [toast]);

  if (!toast) return null;

  return (
    <div className="fixed bottom-4 left-4 z-50 w-[340px] rounded-xl border border-gray-100 bg-white p-2 shadow-2xl">
      <div className="flex items-center justify-between px-2">
        <span className="text-sm font-semibold text-gray-700">
          Thông báo mới
        </span>
        <button
          type="button"
          onClick={() => setToast(null)}
          className="rounded-full p-1 hover:bg-gray-100"
          aria-label="Đóng"
        >
          <X className="h-4 w-4" />
        </button>
      </div>
      <NotificationItem n={toast} compact onOpen={() => setToast(null)} />
    </div>
  );
}
