import { useLocation } from "react-router-dom";

import { auth, chat } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { ChatThread } from "./ChatThread";
import { PresenceDot } from "./presence";
import { closeChatWindow, minimizeChatWindow, openChatWindow, useChatWindows } from "./chatWindows";

function Bubble({ conversationId }: { conversationId: string }) {
  const { data: c } = chat.useConversation(conversationId);
  const name = c?.peer.fullName || c?.peer.username || "Người dùng";
  const { data: presence } = chat.usePresence(c ? [c.peer.userId] : []);
  return (
    <div className="group relative">
      <button
        type="button"
        onClick={() => openChatWindow(conversationId)}
        aria-label={`Mở cuộc trò chuyện với ${name}`}
        title={name}
        className="relative block rounded-full shadow-lg ring-2 ring-white"
      >
        <Avatar path={c?.peer.avatarUrl} name={name} size={48} />
        <PresenceDot online={presence?.[0]?.online} />
        {!!c?.unreadCount && (
          <span className="absolute -right-1 -top-1 flex h-[18px] min-w-[18px] items-center justify-center rounded-full bg-red-600 px-1 text-[11px] font-bold text-white">
            {c.unreadCount}
          </span>
        )}
      </button>
      <button
        type="button"
        onClick={() => closeChatWindow(conversationId)}
        aria-label={`Đóng cuộc trò chuyện với ${name}`}
        className="absolute -left-1 -top-1 hidden h-5 w-5 items-center justify-center rounded-full bg-white text-xs font-bold text-gray-700 shadow group-hover:flex"
      >
        ×
      </button>
    </div>
  );
}

/** Gắn 1 lần ở gốc app. Ẩn ở trang Tin nhắn và trên màn hình nhỏ. */
export function ChatDock() {
  const { pathname } = useLocation();
  const windows = useChatWindows();
  const { data: me } = auth.useMe();

  if (!me?.userId || pathname.startsWith("/messages") || windows.length === 0) return null;

  const open = windows.filter((w) => !w.minimized);
  const minimized = windows.filter((w) => w.minimized);

  return (
    <div className="pointer-events-none fixed bottom-0 right-4 z-40 hidden items-end gap-3 md:flex">
      {open.map((w) => (
        <div
          key={w.conversationId}
          className="pointer-events-auto h-[455px] w-[328px] overflow-hidden rounded-t-lg border border-gray-200 bg-white shadow-2xl"
        >
          <ChatThread
            conversationId={w.conversationId}
            myId={me.userId}
            variant="dock"
            onClose={() => closeChatWindow(w.conversationId)}
            onMinimize={() => minimizeChatWindow(w.conversationId)}
          />
        </div>
      ))}
      {minimized.length > 0 && (
        <div className="pointer-events-auto mb-4 flex flex-col gap-3">
          {minimized.map((w) => (
            <Bubble key={w.conversationId} conversationId={w.conversationId} />
          ))}
        </div>
      )}
    </div>
  );
}
