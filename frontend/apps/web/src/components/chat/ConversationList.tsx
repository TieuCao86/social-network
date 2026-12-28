import { useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { Search } from "lucide-react";
import { formatRelativeTime, useInfiniteScroll, usePeerTyping, type ConversationResponse } from "@social/shared";

import { chat } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { PresenceDot, presenceMap } from "./presence";

const displayName = (c: ConversationResponse) => c.peer.fullName || c.peer.username || "Người dùng";

function ConversationRow({ c, active, myId, online }: { c: ConversationResponse; active: boolean; myId?: string; online?: boolean }) {
  const typing = usePeerTyping(c.conversationId);
  const unread = c.unreadCount > 0;
  const mine = c.lastSenderId === myId;

  return (
    <Link
      to={`/messages/${c.conversationId}`}
      aria-current={active ? "page" : undefined}
      className={`flex items-center gap-3 rounded-lg px-2 py-2 transition ${
        active ? "bg-teal-50" : "hover:bg-gray-100"
      }`}
    >
      <span className="relative shrink-0">
        <Avatar path={c.peer.avatarUrl} name={displayName(c)} size={52} />
        <PresenceDot online={online} size={14} />
      </span>
      <div className="min-w-0 flex-1">
        <p className={`truncate text-[15px] ${unread ? "font-bold text-gray-900" : "font-medium text-gray-900"}`}>
          {displayName(c)}
        </p>
        <p className={`flex gap-1 text-[13px] ${unread ? "font-semibold text-gray-900" : "text-gray-500"}`}>
          {typing ? (
            <span className="text-teal-700">đang nhập...</span>
          ) : (
            <>
              <span className="truncate">
                {mine ? "Bạn: " : ""}
                {c.lastMessagePreview}
              </span>
              {c.lastMessageAt && <span className="shrink-0">· {formatRelativeTime(c.lastMessageAt)}</span>}
            </>
          )}
        </p>
      </div>
      {unread && <span className="h-3 w-3 shrink-0 rounded-full bg-teal-600" aria-label="Chưa đọc" />}
    </Link>
  );
}

export function ConversationList({ activeId, myId }: { activeId?: string; myId?: string }) {
  const [filter, setFilter] = useState("");
  const q = chat.useConversations();
  const loadMoreRef = useInfiniteScroll({
    hasNextPage: !!q.hasNextPage,
    isFetchingNextPage: q.isFetchingNextPage,
    fetchNextPage: q.fetchNextPage,
  });

  const peerIds = useMemo(
    () => (q.data?.pages.flatMap((p) => p.items) ?? []).slice(0, 50).map((c) => c.peer.userId),
    [q.data],
  );
  const presence = presenceMap(chat.usePresence(peerIds).data);

  const items = useMemo(() => {
    const all = q.data?.pages.flatMap((p) => p.items) ?? [];
    const f = filter.trim().toLowerCase();
    return f ? all.filter((c) => displayName(c).toLowerCase().includes(f) || c.peer.username?.toLowerCase().includes(f)) : all;
  }, [q.data, filter]);

  return (
    <div className="flex h-full flex-col">
      <div className="px-4 pb-2 pt-4">
        <h1 className="text-2xl font-bold text-gray-900">Tin nhắn</h1>
        <label className="mt-3 flex items-center gap-2 rounded-full bg-gray-100 px-3 py-2 text-sm text-gray-500 focus-within:ring-2 focus-within:ring-teal-500">
          <Search className="h-4 w-4" />
          <input
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
            placeholder="Tìm trong tin nhắn"
            className="w-full bg-transparent text-gray-900 outline-none placeholder:text-gray-500"
          />
        </label>
      </div>

      <div className="flex-1 overflow-y-auto px-2 pb-2">
        {q.isLoading &&
          Array.from({ length: 6 }).map((_, i) => (
            <div key={i} className="flex items-center gap-3 px-2 py-2">
              <div className="h-[52px] w-[52px] animate-pulse rounded-full bg-gray-200" />
              <div className="flex-1 space-y-2">
                <div className="h-3 w-1/2 animate-pulse rounded bg-gray-200" />
                <div className="h-3 w-3/4 animate-pulse rounded bg-gray-100" />
              </div>
            </div>
          ))}

        {q.isError && <p className="px-3 py-4 text-sm text-red-600">Không tải được danh sách tin nhắn.</p>}

        {!q.isLoading && !q.isError && items.length === 0 && (
          <p className="px-3 py-6 text-sm text-gray-500">
            {filter ? "Không có cuộc trò chuyện nào khớp." : "Chưa có tin nhắn. Vào trang cá nhân của bạn bè và bấm “Nhắn tin” để bắt đầu."}
          </p>
        )}

        {items.map((c) => (
          <ConversationRow key={c.conversationId} c={c} active={c.conversationId === activeId} myId={myId} online={presence.get(c.peer.userId)?.online} />
        ))}
        <div ref={loadMoreRef} className="h-4" />
      </div>
    </div>
  );
}
