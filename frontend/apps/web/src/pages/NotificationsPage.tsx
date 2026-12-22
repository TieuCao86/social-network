import { useState } from "react";
import { useInfiniteScroll } from "@social/shared";

import { notification } from "../api/client";
import { Navbar } from "../components/ui/Navbar";
import { NotificationItem } from "../components/notification/NotificationItem";

export function NotificationsPage() {
  const [activeTab, setActiveTab] = useState("");
  const [onlyUnread, setOnlyUnread] = useState(false);

  const q = notification.useNotifications(20);
  const { data: unread = 0 } = notification.useUnreadCount();
  const markAll = notification.useMarkAllRead();

  const loadMoreRef = useInfiniteScroll({
    fetchNextPage: q.fetchNextPage,
    hasNextPage: !!q.hasNextPage,
    isFetchingNextPage: q.isFetchingNextPage,
  });

  const items = (q.data?.pages.flatMap((p) => p.items) ?? []).filter((n) => !onlyUnread || !n.read);
  const chip = (on: boolean) =>
    `rounded-full px-3 py-1.5 text-sm font-semibold transition ${
      on ? "bg-teal-100 text-teal-700" : "text-gray-700 hover:bg-gray-100"
    }`;

  return (
    <div className="min-h-screen bg-[#f0f2f5]">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <main className="mx-auto max-w-[680px] p-4">
        <div className="rounded-lg bg-white p-3 shadow-[0_1px_2px_rgba(0,0,0,0.2)]">
          <div className="flex items-center justify-between px-2 py-1">
            <h1 className="text-2xl font-bold">Thông báo</h1>
            <button
              type="button"
              disabled={unread === 0 || markAll.isPending}
              onClick={() => markAll.mutate()}
              className="text-sm font-semibold text-teal-700 hover:underline disabled:text-gray-400 disabled:no-underline"
            >
              Đánh dấu tất cả là đã đọc
            </button>
          </div>

          <div className="mb-2 flex gap-1 px-1">
            <button type="button" className={chip(!onlyUnread)} onClick={() => setOnlyUnread(false)}>
              Tất cả
            </button>
            <button type="button" className={chip(onlyUnread)} onClick={() => setOnlyUnread(true)}>
              Chưa đọc {unread > 0 ? `(${unread})` : ""}
            </button>
          </div>

          {q.isLoading ? (
            <p className="p-6 text-center text-gray-500">Đang tải…</p>
          ) : items.length === 0 ? (
            <p className="p-10 text-center text-gray-500">
              {onlyUnread ? "Bạn đã đọc hết thông báo." : "Bạn chưa có thông báo nào."}
            </p>
          ) : (
            items.map((n) => <NotificationItem key={n.id} n={n} />)
          )}

          <div ref={loadMoreRef} />
          {q.isFetchingNextPage && <p className="py-3 text-center text-sm text-gray-500">Đang tải thêm…</p>}
        </div>
      </main>
    </div>
  );
}