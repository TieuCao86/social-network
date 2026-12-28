import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { ArrowLeft, Maximize2, MessageSquare, Search, SquarePen } from "lucide-react";
import {
  createUserService,
  formatRelativeTime,
  getApiClient,
  getErrorMessage,
  useInfiniteScroll,
  usePeerTyping,
  type ConversationResponse,
  type UserSearchResponse,
} from "@social/shared";

import { auth, chat } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { PresenceDot, presenceMap } from "./presence";
import { toast } from "../ui/toast";
import { openChatWindow } from "./chatWindows";

const nameOf = (c: ConversationResponse) => c.peer.fullName || c.peer.username || "Người dùng";

/** Màn hình nhỏ không có cửa sổ chat nổi → mở trang Tin nhắn */
const useOpenChat = () => {
  const navigate = useNavigate();
  return (conversationId: string) => {
    if (window.matchMedia("(min-width: 768px)").matches) openChatWindow(conversationId);
    else navigate(`/messages/${conversationId}`);
  };
};

function Row({ c, myId, onPick, online }: { c: ConversationResponse; myId?: string; onPick: () => void; online?: boolean }) {
  const typing = usePeerTyping(c.conversationId);
  const unread = c.unreadCount > 0;
  return (
    <button
      type="button"
      onClick={onPick}
      className="flex w-full items-center gap-3 rounded-lg px-2 py-2 text-left transition hover:bg-gray-100"
    >
      <span className="relative shrink-0">
        <Avatar path={c.peer.avatarUrl} name={nameOf(c)} size={56} />
        <PresenceDot online={online} size={14} />
      </span>
      <span className="min-w-0 flex-1">
        <span className={`block truncate text-[15px] text-gray-900 ${unread ? "font-bold" : "font-medium"}`}>{nameOf(c)}</span>
        <span className={`flex gap-1 text-[13px] ${unread ? "font-semibold text-gray-900" : "text-gray-500"}`}>
          {typing ? (
            <span className="text-teal-700">đang nhập...</span>
          ) : (
            <>
              <span className="truncate">{c.lastSenderId === myId ? "Bạn: " : ""}{c.lastMessagePreview}</span>
              {c.lastMessageAt && <span className="shrink-0">· {formatRelativeTime(c.lastMessageAt)}</span>}
            </>
          )}
        </span>
      </span>
      {unread && <span className="h-3 w-3 shrink-0 rounded-full bg-teal-600" aria-label="Chưa đọc" />}
    </button>
  );
}

/** "Tin nhắn mới": tìm người theo tên rồi mở cuộc trò chuyện */
function NewMessage({ onBack, onOpened }: { onBack: () => void; onOpened: (conversationId: string) => void }) {
  const [q, setQ] = useState("");
  const [results, setResults] = useState<UserSearchResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const open = chat.useOpenConversation();

  useEffect(() => {
    const keyword = q.trim();
    if (!keyword) {
      setResults([]);
      return;
    }
    let cancelled = false;
    const t = setTimeout(async () => {
      setLoading(true);
      try {
        const page = await createUserService(getApiClient()).searchUsers(keyword, 0, 8);
        if (!cancelled) setResults(page.content);
      } catch {
        if (!cancelled) setResults([]);
      } finally {
        if (!cancelled) setLoading(false);
      }
    }, 300);
    return () => {
      cancelled = true;
      clearTimeout(t);
    };
  }, [q]);

  const pick = (u: UserSearchResponse) =>
    open.mutate(u.userId, {
      onSuccess: (c) => onOpened(c.conversationId),
      onError: (e) => toast.error(getErrorMessage(e)),
    });

  return (
    <div className="flex max-h-[calc(100vh-90px)] flex-col">
      <div className="flex items-center gap-2 px-3 pb-2 pt-3">
        <button type="button" onClick={onBack} aria-label="Quay lại" className="rounded-full p-1.5 hover:bg-gray-100">
          <ArrowLeft className="h-5 w-5 text-gray-700" />
        </button>
        <h2 className="text-xl font-bold text-gray-900">Tin nhắn mới</h2>
      </div>
      <label className="mx-3 flex items-center gap-2 rounded-full bg-gray-100 px-3 py-2 text-sm focus-within:ring-2 focus-within:ring-teal-500">
        <span className="text-gray-500">Đến:</span>
        <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder="Nhập tên hoặc username"
          className="w-full bg-transparent text-gray-900 outline-none" />
      </label>
      <div className="mt-2 flex-1 overflow-y-auto px-2 pb-2">
        {loading && <p className="px-2 py-3 text-sm text-gray-500">Đang tìm...</p>}
        {!loading && q.trim() && results.length === 0 && <p className="px-2 py-3 text-sm text-gray-500">Không tìm thấy ai.</p>}
        {results.map((u) => (
          <button key={u.userId} type="button" onClick={() => pick(u)} disabled={open.isPending}
            className="flex w-full items-center gap-3 rounded-lg px-2 py-2 text-left hover:bg-gray-100 disabled:opacity-60">
            <Avatar path={null} name={u.fullName || u.username} size={40} />
            <span className="min-w-0">
              <span className="block truncate font-medium text-gray-900">{u.fullName || u.username}</span>
              <span className="block truncate text-xs text-gray-500">@{u.username}</span>
            </span>
          </button>
        ))}
      </div>
    </div>
  );
}

/** Nút Tin nhắn trên Navbar: xổ ra "Đoạn chat" giống Messenger */
export function MessengerButton() {
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  const [view, setView] = useState<"list" | "new">("list");
  const [tab, setTab] = useState<"all" | "unread">("all");
  const [filter, setFilter] = useState("");
  const ref = useRef<HTMLDivElement>(null);
  const { data: unread = 0 } = chat.useChatUnreadCount();
  const { data: me } = auth.useMe();
  const q = chat.useConversations();
  const openChat = useOpenChat();
  const peerIds = useMemo(
    () => (open ? (q.data?.pages.flatMap((p) => p.items) ?? []).slice(0, 50).map((c) => c.peer.userId) : []),
    [open, q.data],
  );
  const presence = presenceMap(chat.usePresence(peerIds).data);
  const loadMoreRef = useInfiniteScroll({
    hasNextPage: !!q.hasNextPage,
    isFetchingNextPage: q.isFetchingNextPage,
    fetchNextPage: q.fetchNextPage,
  });

  useEffect(() => {
    if (!open) {
      setView("list");
      return;
    }
    const close = (e: MouseEvent) => {
      if (!ref.current?.contains(e.target as Node)) setOpen(false);
    };
    const esc = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    document.addEventListener("mousedown", close);
    document.addEventListener("keydown", esc);
    return () => {
      document.removeEventListener("mousedown", close);
      document.removeEventListener("keydown", esc);
    };
  }, [open]);

  const items = useMemo(() => {
    const all = q.data?.pages.flatMap((p) => p.items) ?? [];
    const f = filter.trim().toLowerCase();
    return all.filter(
      (c) => (tab === "all" || c.unreadCount > 0) && (!f || nameOf(c).toLowerCase().includes(f) || c.peer.username?.toLowerCase().includes(f)),
    );
  }, [q.data, filter, tab]);

  const pick = (id: string) => {
    setOpen(false);
    openChat(id);
  };

  const active = open || pathname.startsWith("/messages");
  const chip = (on: boolean) =>
    `rounded-full px-3 py-1.5 text-sm font-semibold transition ${on ? "bg-teal-100 text-teal-700" : "text-gray-700 hover:bg-gray-100"}`;

  return (
    <div className="relative" ref={ref}>
      <button
        type="button"
        onClick={() => setOpen((o) => !o)}
        aria-expanded={open}
        aria-label={unread > 0 ? `Tin nhắn, ${unread} cuộc trò chuyện chưa đọc` : "Tin nhắn"}
        className={`relative flex h-10 w-10 items-center justify-center rounded-full transition ${
          active ? "bg-teal-100 text-teal-700" : "bg-gray-200 text-gray-800 hover:bg-gray-300"
        }`}
      >
        <MessageSquare className="h-5 w-5" />
        {unread > 0 && (
          <span className="absolute -right-1 -top-1 flex h-[19px] min-w-[19px] items-center justify-center rounded-full bg-red-600 px-1 text-[11px] font-bold text-white ring-2 ring-white">
            {unread > 99 ? "99+" : unread}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 top-12 z-50 w-[360px] max-w-[calc(100vw-16px)] overflow-hidden rounded-xl border border-gray-100 bg-white shadow-2xl">
          {view === "new" ? (
            <NewMessage onBack={() => setView("list")} onOpened={pick} />
          ) : (
            <div className="flex max-h-[calc(100vh-90px)] flex-col">
              <div className="flex items-center justify-between px-4 pt-3">
                <h2 className="text-2xl font-bold text-gray-900">Đoạn chat</h2>
                <div className="flex items-center gap-1 text-gray-700">
                  <Link to="/messages" onClick={() => setOpen(false)} aria-label="Mở trang Tin nhắn" title="Xem tất cả" className="rounded-full p-2 hover:bg-gray-100">
                    <Maximize2 className="h-4 w-4" />
                  </Link>
                  <button type="button" onClick={() => setView("new")} aria-label="Tin nhắn mới" title="Tin nhắn mới" className="rounded-full p-2 hover:bg-gray-100">
                    <SquarePen className="h-4 w-4" />
                  </button>
                </div>
              </div>

              <label className="mx-4 mt-3 flex items-center gap-2 rounded-full bg-gray-100 px-3 py-2 text-sm text-gray-500 focus-within:ring-2 focus-within:ring-teal-500">
                <Search className="h-4 w-4" />
                <input value={filter} onChange={(e) => setFilter(e.target.value)} placeholder="Tìm kiếm trên Messenger"
                  className="w-full bg-transparent text-gray-900 outline-none" />
              </label>

              <div className="flex gap-1 px-4 py-2">
                <button type="button" className={chip(tab === "all")} onClick={() => setTab("all")}>Tất cả</button>
                <button type="button" className={chip(tab === "unread")} onClick={() => setTab("unread")}>Chưa đọc</button>
              </div>

              <div className="flex-1 overflow-y-auto px-2 pb-1">
                {q.isLoading && <p className="px-3 py-6 text-center text-sm text-gray-500">Đang tải...</p>}
                {q.isError && <p className="px-3 py-6 text-center text-sm text-red-600">Không tải được tin nhắn.</p>}
                {!q.isLoading && !q.isError && items.length === 0 && (
                  <p className="px-3 py-6 text-center text-sm text-gray-500">
                    {filter ? "Không có cuộc trò chuyện nào khớp." : tab === "unread" ? "Bạn đã đọc hết tin nhắn." : "Chưa có tin nhắn. Bấm nút bút để nhắn cho ai đó."}
                  </p>
                )}
                {items.map((c) => (
                  <Row key={c.conversationId} c={c} myId={me?.userId} onPick={() => pick(c.conversationId)} online={presence.get(c.peer.userId)?.online} />
                ))}
                <div ref={loadMoreRef} className="h-2" />
              </div>

              <Link to="/messages" onClick={() => setOpen(false)}
                className="block border-t border-gray-200 py-3 text-center text-[15px] font-semibold text-teal-700 hover:bg-gray-50">
                Xem tất cả trong Messenger
              </Link>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
