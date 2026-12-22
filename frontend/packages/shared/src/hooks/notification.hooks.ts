import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
  type InfiniteData,
  type QueryClient,
} from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { queryKeys } from "../constants/queryKeys";
import { createNotificationService } from "../services/notification.service";
import type { CursorPage } from "../types/api";
import type { NotificationResponse, PushPlatform } from "../types/notification";

export type NotificationPages = InfiniteData<CursorPage<NotificationResponse>, string | null>;

/** Sửa từng thông báo trong cache danh sách */
export function patchNotificationList(
  qc: QueryClient,
  fn: (n: NotificationResponse) => NotificationResponse,
) {
  qc.setQueryData<NotificationPages>(queryKeys.notifications.list(), (old) =>
    old ? { ...old, pages: old.pages.map((p) => ({ ...p, items: p.items.map(fn) })) } : old,
  );
}

export const createNotificationHooks = (client: ApiClient) => {
  const service = createNotificationService(client);

  const useNotifications = (size = 15, enabled = true) =>
    useInfiniteQuery({
      queryKey: queryKeys.notifications.list(),
      queryFn: ({ pageParam }) => service.list(pageParam, size),
      initialPageParam: null as string | null,
      getNextPageParam: (last) => (last.hasNext ? last.nextCursor : undefined),
      enabled,
    });

  const useUnreadCount = (enabled = true) =>
    useQuery({
      queryKey: queryKeys.notifications.unread(),
      queryFn: () => service.unreadCount(),
      enabled,
      staleTime: 30_000,
    });

  /** Đọc 1 thông báo: đổi ngay trên giao diện, lỗi thì trả lại */
  const useMarkRead = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: (id: string) => service.markRead(id),
      onMutate: async (id) => {
        await qc.cancelQueries({ queryKey: queryKeys.notifications.all });
        const prevList = qc.getQueryData<NotificationPages>(queryKeys.notifications.list());
        const prevUnread = qc.getQueryData<number>(queryKeys.notifications.unread());

        const wasUnread = prevList?.pages.some((p) => p.items.some((n) => n.id === id && !n.read)) ?? false;
        patchNotificationList(qc, (n) => (n.id === id ? { ...n, read: true } : n));
        if (wasUnread && prevUnread) {
          qc.setQueryData(queryKeys.notifications.unread(), Math.max(0, prevUnread - 1));
        }
        return { prevList, prevUnread };
      },
      onError: (_e, _id, ctx) => {
        qc.setQueryData(queryKeys.notifications.list(), ctx?.prevList);
        qc.setQueryData(queryKeys.notifications.unread(), ctx?.prevUnread);
      },
    });
  };

  const useMarkAllRead = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: () => service.markAllRead(),
      onMutate: async () => {
        await qc.cancelQueries({ queryKey: queryKeys.notifications.all });
        const prevList = qc.getQueryData<NotificationPages>(queryKeys.notifications.list());
        const prevUnread = qc.getQueryData<number>(queryKeys.notifications.unread());
        patchNotificationList(qc, (n) => ({ ...n, read: true }));
        qc.setQueryData(queryKeys.notifications.unread(), 0);
        return { prevList, prevUnread };
      },
      onError: (_e, _v, ctx) => {
        qc.setQueryData(queryKeys.notifications.list(), ctx?.prevList);
        qc.setQueryData(queryKeys.notifications.unread(), ctx?.prevUnread);
      },
    });
  };

  const useRegisterPushToken = () =>
    useMutation({
      mutationFn: ({ token, platform }: { token: string; platform: PushPlatform }) =>
        service.registerPushToken(token, platform),
    });

  return {
    service,
    useNotifications,
    useUnreadCount,
    useMarkRead,
    useMarkAllRead,
    useRegisterPushToken,
  };
};