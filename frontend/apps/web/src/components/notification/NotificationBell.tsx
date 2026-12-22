import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Bell } from "lucide-react";

import { notification } from "../../api/client";
import { NotificationItem } from "./NotificationItem";

export function NotificationBell() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [onlyUnread, setOnlyUnread] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  const { data: unread = 0 } = notification.useUnreadCount();
  const list = notification.useNotifications(15, open); // chỉ tải khi mở
  const markAll = notification.useMarkAllRead();

  useEffect(() => {
    if (!open) return;
    const close = (e: MouseEvent) => {
      if (!ref.current?.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener("mousedown", close);
    return () => document.removeEventListener("mousedown", close);
  }, [open]);

  const items = (list.data?.pages.flatMap((p) => p.items) ?? []).filter((n) => !onlyUnread || !n.read);
  const chip = (on: boolean) =>
    `rounded-full px-3 py-1.5 text-sm font-semibold transition ${
      on ? "bg-teal-100 text-teal-700" : "text-gray-700 hover:bg-gray-100"
    }`;

  return (
    <div className="relative" ref={ref}>
      <button
        type="button"
        onClick={() => setOpen((o) => !o)}
        aria-label="Thông báo"
        className={`relative flex h-10 w-10 items-center justify-center rounded-full transition ${
          open ? "bg-teal-100 text-teal-700" : "bg-gray-200 text-gray-800 hover:bg-gray-300"
        }`}
      >
        <Bell className="h-5 w-5" />
        {unread > 0 && (
          <span className="absolute -right-1 -top-1 flex h-[19px] min-w-[19px] items-center justify-center rounded-full bg-red-600 px-1 text-[11px] font-bold text-white ring-2 ring-white">
            {unread > 99 ? "99+" : unread}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 top-12 z-50 max-h-[calc(100vh-80px)] w-[360px] overflow-y-auto rounded-xl border border-gray-100 bg-white p-2 shadow-2xl">
          <div className="flex items-center justify-between px-2 pb-1 pt-1">
            <h2 className="text-2xl font-bold">Thông báo</h2>
            <button
              type="button"
              disabled={unread === 0 || markAll.isPending}
              onClick={() => markAll.mutate()}
              className="text-sm font-semibold text-teal-700 hover:underline disabled:text-gray-400 disabled:no-underline"
            >
              Đánh dấu đã đọc
            </button>
          </div>

          <div className="mb-1 flex gap-1 px-1">
            <button type="button" className={chip(!onlyUnread)} onClick={() => setOnlyUnread(false)}>
              Tất cả
            </button>
            <button type="button" className={chip(onlyUnread)} onClick={() => setOnlyUnread(true)}>
              Chưa đọc
            </button>
          </div>

          {list.isLoading ? (
            <p className="p-4 text-center text-sm text-gray-500">Đang tải…</p>
          ) : items.length === 0 ? (
            <p className="p-6 text-center text-sm text-gray-500">
              {onlyUnread ? "Bạn đã đọc hết thông báo." : "Bạn chưa có thông báo nào."}
            </p>
          ) : (
            items.map((n) => <NotificationItem key={n.id} n={n} compact onOpen={() => setOpen(false)} />)
          )}

          {list.hasNextPage && (
            <button
              type="button"
              onClick={() => list.fetchNextPage()}
              disabled={list.isFetchingNextPage}
              className="mt-1 w-full rounded-md bg-gray-100 py-2 text-sm font-semibold hover:bg-gray-200"
            >
              {list.isFetchingNextPage ? "Đang tải…" : "Xem thông báo trước đó"}
            </button>
          )}

          <button
            type="button"
            onClick={() => {
              setOpen(false);
              navigate("/notifications");
            }}
            className="mt-1 w-full rounded-md py-2 text-sm font-semibold text-teal-700 hover:bg-gray-100"
          >
            Xem tất cả
          </button>
        </div>
      )}
    </div>
  );
}